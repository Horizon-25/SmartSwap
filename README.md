# 📱 SmartSwap — Wireless Phone-to-Phone Transfer

Offline phone-to-phone data transfer via Wi‑Fi hotspot + QR code pairing.  
No cables, no internet, no cloud.

---

## ✨ Features

| Feature | Description |
|---------|-------------|
| **Send Files** | Select individual files and push to another device |
| **Receive Files** | Accept files from any sender via QR scan |
| **Send Full Backup** | One-tap backup of media, contacts, SMS, call logs |
| **Receive Full Backup** | Pull complete backup from another phone |
| **Optional APKs** | Include installed app packages in backup |
| **Optional App Data** | Game saves, settings via Shizuku |
| **Copy‑Only** | Nothing is ever moved or deleted from source |
| **Offline** | Direct Wi‑Fi, no internet needed |
| **Cross‑Brand** | Works on any Android device |

---

## 🔄 How It Works

| Step | Sender | Receiver |
|------|--------|----------|
| 1 | Tap "Send Files" or "Send Full Backup" | Tap "Receive Files" or "Receive Full Backup" |
| 2 | Select files (manual mode) | App creates local Wi‑Fi hotspot |
| 3 | Tap "Scan QR" | QR code appears on screen |
| 4 | Scan receiver's QR code | TCP server waits on port 9999 |
| 5 | Auto-connect to hotspot | Connection established |
| 6 | Stream files over TCP socket | Save to Downloads/ or Documents/ |

---

## 📂 Backup Coverage

| Category | Included | Requires |
|----------|----------|----------|
| Photos & Videos | ✅ Always | Storage permission |
| Music & Audio | ✅ Always | Storage permission |
| Documents & Downloads | ✅ Always | Storage permission |
| Contacts (.vcf) | ✅ Always | Contacts permission |
| SMS Messages | ✅ Always | SMS permission |
| Call Logs | ✅ Always | Call Log permission |
| Installed APKs | ⚠️ Optional | User confirmation |
| App Data (saves/settings) | ⚠️ Optional | Shizuku running on sender |

---

## 🛠 Tech Stack

| Component | Technology |
|-----------|------------|
| Language | Kotlin |
| Networking | TCP Sockets |
| QR Code | ZXing |
| Wi‑Fi Hotspot | WifiManager API |
| Contacts/SMS/Calls | Android Content Providers |
| Elevated Access | Shizuku API |
| UI | Material Components |

---

## 📲 Installation

### Option 1 — Download Release APK
Grab the latest build from the [Releases Page](https://github.com/Horizon-25/SmartSwap/releases).

1. Download the `.apk` file.  
2. Transfer it to your Android device.  
3. Enable **Install from Unknown Sources** in settings.  
4. Install and launch SmartSwap.

### Option 2 — Build from Source
```bash
git clone https://github.com/Horizon-25/SmartSwap.git
cd SmartSwap
./gradlew assembleDebug
