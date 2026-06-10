package com.horizon.smartswap.engine

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Environment
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.horizon.smartswap.R
import java.io.*
import java.net.ServerSocket
import java.net.Socket

object WirelessEngine {
    const val DEFAULT_PORT = 8765
    private const val BUFFER = 65536

    // Transfer type flags sent in header
    private const val TYPE_FILES  = 1
    private const val TYPE_BACKUP = 2

    fun getLocalIpAddress(context: Context): String? {
        @Suppress("DEPRECATION")
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val ip = wm.connectionInfo.ipAddress
        if (ip == 0) return null
        return String.format("%d.%d.%d.%d",
            ip and 0xff, ip shr 8 and 0xff, ip shr 16 and 0xff, ip shr 24 and 0xff)
    }

    // ── Send selected files ───────────────────────────────────────────────────
    fun sendFiles(
        context: Context, uris: List<Uri>, ip: String, port: Int,
        onProgress: (done: Long, total: Long, name: String) -> Unit
    ): Boolean {
        return try {
            Socket(ip, port).use { sock ->
                val out = DataOutputStream(BufferedOutputStream(sock.getOutputStream()))
                out.writeInt(TYPE_FILES)
                out.writeInt(uris.size)
                val totalSize = uris.sumOf { getFileSize(context, it) }
                out.writeLong(totalSize)
                var sent = 0L
                uris.forEach { uri ->
                    val name = getFileName(context, uri) ?: "file"
                    val size = getFileSize(context, uri)
                    out.writeUTF(name)
                    out.writeLong(size)
                    context.contentResolver.openInputStream(uri)?.use { inp ->
                        val buf = ByteArray(BUFFER)
                        var n: Int
                        while (inp.read(buf).also { n = it } != -1) {
                            out.write(buf, 0, n)
                            sent += n
                            onProgress(sent, totalSize, name)
                        }
                    }
                }
                out.flush()
                true
            }
        } catch (e: Exception) { e.printStackTrace(); false }
    }

    // ── Send full backup ──────────────────────────────────────────────────────
    fun sendFullBackup(
        context: Context, ip: String, port: Int,
        includeApks: Boolean, includeAppData: Boolean,
        onProgress: (done: Long, total: Long, name: String) -> Unit
    ): Boolean {
        val backupFolders = listOf("DCIM", "Pictures", "Music", "Movies",
            "Download", "Documents", "Ringtones")
        val files = mutableListOf<Pair<String, Long>>() // path, size

        backupFolders.forEach { folder ->
            val dir = Environment.getExternalStoragePublicDirectory(folder)
            if (dir.exists()) collectLocalFiles(dir, files, folder)
        }

        // Contacts VCF
        val vcf = ContactsBackupEngine(context).exportToFile()
        if (vcf != null) files.add(vcf.absolutePath to vcf.length())

        if (includeApks) {
            context.packageManager.getInstalledApplications(0).forEach { app ->
                val apk = File(app.sourceDir)
                if (apk.exists()) files.add(apk.absolutePath to apk.length())
            }
        }

        return try {
            Socket(ip, port).use { sock ->
                val out = DataOutputStream(BufferedOutputStream(sock.getOutputStream()))
                out.writeInt(TYPE_BACKUP)
                out.writeInt(files.size)
                val totalSize = files.sumOf { it.second }
                out.writeLong(totalSize)
                var sent = 0L
                files.forEach { (path, size) ->
                    val name = File(path).name
                    out.writeUTF(name)
                    out.writeLong(size)
                    FileInputStream(path).use { inp ->
                        val buf = ByteArray(BUFFER)
                        var n: Int
                        while (inp.read(buf).also { n = it } != -1) {
                            out.write(buf, 0, n)
                            sent += n
                            onProgress(sent, totalSize, name)
                        }
                    }
                }
                out.flush()
                true
            }
        } catch (e: Exception) { e.printStackTrace(); false }
    }

    // ── Receiver (handles both files and backup) ──────────────────────────────
    fun startReceiver(
        context: Context, port: Int, isBackup: Boolean,
        onProgress: (done: Long, total: Long, name: String) -> Unit
    ): Boolean {
        return try {
            ServerSocket(port).use { server ->
                server.accept().use { sock ->
                    val inp = DataInputStream(BufferedInputStream(sock.getInputStream()))
                    val type      = inp.readInt()
                    val fileCount = inp.readInt()
                    val totalSize = inp.readLong()
                    val destDir   = if (isBackup || type == TYPE_BACKUP) {
                        File(Environment.getExternalStoragePublicDirectory(
                            Environment.DIRECTORY_DOCUMENTS), "SmartSwap_Backup")
                    } else {
                        File(Environment.getExternalStoragePublicDirectory(
                            Environment.DIRECTORY_DOWNLOADS), "SmartSwap_Received")
                    }.also { it.mkdirs() }

                    var received = 0L
                    repeat(fileCount) {
                        val name = inp.readUTF()
                        val size = inp.readLong()
                        val dest = uniqueFile(destDir, name)
                        FileOutputStream(dest).use { fos ->
                            val buf = ByteArray(BUFFER)
                            var rem = size
                            while (rem > 0) {
                                val n = inp.read(buf, 0, minOf(buf.size.toLong(), rem).toInt())
                                if (n == -1) break
                                fos.write(buf, 0, n)
                                received += n
                                rem -= n
                                onProgress(received, totalSize, name)
                            }
                        }
                    }
                    true
                }
            }
        } catch (e: Exception) { e.printStackTrace(); false }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────
    private fun collectLocalFiles(dir: File, out: MutableList<Pair<String, Long>>, tag: String) {
        dir.listFiles()?.forEach { f ->
            if (f.isDirectory) collectLocalFiles(f, out, tag)
            else out.add(f.absolutePath to f.length())
        }
    }

    private fun uniqueFile(dir: File, name: String): File {
        var f = File(dir, name); var i = 1
        val dot = name.lastIndexOf('.'); val base = if (dot>0) name.substring(0,dot) else name
        val ext = if (dot>0) name.substring(dot) else ""
        while (f.exists()) { f = File(dir, "${base}_$i$ext"); i++ }
        return f
    }

    private fun getFileName(context: Context, uri: Uri): String? =
        context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val col = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            c.moveToFirst(); if (col >= 0) c.getString(col) else null
        }

    private fun getFileSize(context: Context, uri: Uri): Long =
        context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val col = c.getColumnIndex(android.provider.OpenableColumns.SIZE)
            c.moveToFirst(); if (col >= 0) c.getLong(col) else 0L
        } ?: 0L

    // ── Foreground service ────────────────────────────────────────────────────
    class TransferService : Service() {
        override fun onBind(intent: Intent?): IBinder? = null
        override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
            startForeground(1, buildNotification()); return START_NOT_STICKY
        }
        private fun buildNotification(): Notification {
            val ch = "ss_transfer"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                getSystemService(NotificationManager::class.java)
                    .createNotificationChannel(NotificationChannel(ch, "File Transfer", NotificationManager.IMPORTANCE_LOW))
            }
            return NotificationCompat.Builder(this, ch)
                .setContentTitle("SmartSwap").setContentText("Transferring...")
                .setSmallIcon(R.drawable.ic_wifi).build()
        }
    }
}