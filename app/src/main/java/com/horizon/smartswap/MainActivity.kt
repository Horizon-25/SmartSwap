package com.horizon.smartswap

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.horizon.smartswap.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.cardSendFilesWifi.setOnClickListener    { open(TransferActivity.MODE_WIFI_SEND_FILES) }
        binding.cardReceiveFilesWifi.setOnClickListener  { open(TransferActivity.MODE_WIFI_RECEIVE_FILES) }
        binding.cardSendBackupWifi.setOnClickListener   { open(TransferActivity.MODE_WIFI_SEND_BACKUP) }
        binding.cardReceiveBackupWifi.setOnClickListener { open(TransferActivity.MODE_WIFI_RECEIVE_BACKUP) }
    }

    private fun open(mode: String) {
        startActivity(Intent(this, TransferActivity::class.java)
            .putExtra(TransferActivity.EXTRA_MODE, mode))
    }
}