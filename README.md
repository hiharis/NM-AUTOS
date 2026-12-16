<div align="center">

# NM Billing

**A fast, offline-first inventory and billing app for small shops, built for Android.**

Search parts in seconds, make a bill, get a clean PDF invoice, and keep every past bill and backup on your own phone.

![Platform](https://img.shields.io/badge/platform-Android-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)
![Database](https://img.shields.io/badge/database-Room%20(SQLite)-003B57)
![License](https://img.shields.io/badge/license-MIT-blue)
![Status](https://img.shields.io/badge/status-in%20development-orange)

[Download](https://github.com/hiharis/NM-AUTOS/releases/latest) · [Report a bug](https://github.com/hiharis/NM-AUTOS/issues) · [Releases](https://github.com/hiharis/NM-AUTOS/releases)

</div>

---

## Overview

NM Billing is a general inventory and billing application for small retail shops. It was first built for a motorcycle spare parts shop in Pakistan, but nothing in it is specific to one trade. If you sell items with a name and a price, it fits.

It is designed for one person at a counter on a phone: large buttons, very little typing, and no waiting.

## Screenshots

> Add screenshots here after your first release.
>
> | Home | New Bill | Parts Inventory | Invoice PDF |
> | :---: | :---: | :---: | :---: |
> | `docs/home.png` | `docs/new-bill.png` | `docs/parts.png` | `docs/invoice.png` |

## Features

**Inventory**
- Parts list with instant search across name, code and aliases (nicknames, Roman Urdu, spelling variants)
- Add, edit and remove parts; selling price, optional purchase price and optional stock
- CSV import with a format guide and a preview that shows errors before anything is saved
- Separate parts catalog per shop

**Billing**
- Multiple shops in one app, each with its own name, details and bill numbering
- New bill with quantity controls, add many items in one visit, and custom one-off items
- Optional labor cost, plus a discount or addition
- Draft bills, and yearly bill numbers like `NMA-2026-0001` with no skipped numbers
- Whole-rupee totals, rounded half up

**Invoices**
- Clean A4 PDF from one fixed template, with shop header, owner name, phone and address
- Location QR code for the shop
- In-app preview before downloading
- Download to the phone's Downloads folder
- Private cost and margin data is never printed on the invoice

**History and safety**
- Past bills, searchable, reopened as the exact PDF that was issued
- Automatic backups to a local `NMBilling` folder that survives reinstall
- Restore from backup after a reinstall
- Edit shop details any time from Settings

**Updates**
- The app checks GitHub Releases on start and offers newer builds
- Newer is decided by build date and time, not by the version name
- The APK checksum (SHA-256) is verified before installing

## Tech stack

| Layer | Choice |
| --- | --- |
| Language | Kotlin |
| UI | Jetpack Compose, Material 3 |
| Architecture | MVVM with repositories |
| Storage | Room (SQLite) |
| PDF | Android built-in `PdfDocument` and `PdfRenderer` |
| Networking | `HttpURLConnection` (update check only) |

Package: `com.nmautos.billing`

## Installation

1. Open the [latest release](https://github.com/hiharis/NM-AUTOS/releases/latest).
2. Download `nmbilling-<version>.apk` on your Android phone.
3. Tap the file and allow **Install unknown apps** if Android asks.
4. Open the app and pick your shop.

Requires Android 8.0 or newer. *(Update this line to match the `minSdk` in your Gradle file.)*

## Getting started

1. Open **Settings** and enter your shop name, owner, phone and address.
2. Go to **Parts Inventory** and tap **Import CSV**, or add parts by hand.
3. Tap **+ New Bill**, add items, and tap **Finalize**.
4. Check the preview, then tap **Download PDF**.

### CSV format

The first row must be these column names. Other columns are ignored.

```csv
canonical_name,aliases,default_price,part_code
Piston,piston|pistan|pis,1600,
Front Tire,front tire|tyre,2100,
```

| Column | Required | Notes |
| --- | --- | --- |
| `canonical_name` | Yes | The part name |
| `default_price` | Yes | Selling price in whole rupees, `1600` or `1,600` |
| `aliases` | No | Other names, separated by `\|` |
| `part_code` | No | Your own code or SKU |

## Backup and restore

Data is stored on the phone, so backups matter.

- The app creates a folder `NMBilling/` on the phone's storage with `Invoices/` and `Backups/` inside.
- A backup runs after every finalized bill and once a day on start.
- After a reinstall, the app finds the folder and offers to restore.
- Backups live on the same phone. **Copy the `NMBilling` folder to a PC, another phone or cloud storage regularly.**

## Permissions

| Permission | Why |
| --- | --- |
| `INTERNET` | Check GitHub for new releases and download the update |
| `REQUEST_INSTALL_PACKAGES` | Install the downloaded update |
| `MANAGE_EXTERNAL_STORAGE` | Keep the backup folder outside the app so it survives reinstall |

The app has no ads, no analytics and no account system. Shop data stays on the phone unless you copy or share it yourself. The internet is used only to check GitHub for updates.

## Build from source

```bash
git clone https://github.com/hiharis/NM-AUTOS.git
cd NM-AUTOS
./gradlew assembleDebug
```

The debug APK is created in `app/build/outputs/apk/debug/`. You need JDK 17 and the Android SDK.

### Release builds

Release builds are signed with a key read from environment variables, never stored in the repository:

`KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`

Every release must use the same key, and the version code must go up each time, or Android will refuse to install the update over the old app.

## Roadmap

- [x] Shop switcher and shop settings
- [x] Parts inventory with alias search
- [x] CSV import
- [x] Retail billing with labor, discount and addition
- [x] PDF invoice with preview and download
- [ ] Past bills history
- [ ] Automatic local backup and restore
- [ ] In-app update from GitHub
- [ ] Government contract mode with GST and a private margin panel
- [ ] PIN lock for settings

## License

Released under the [MIT License](LICENSE). You are free to use, copy, modify and distribute this software. It is provided "as is", without warranty of any kind.

NM Billing is a billing helper, not certified tax software. You are responsible for following the invoicing and tax rules where you operate. Shop names, logos, phone numbers and location codes belong to their owners. Unofficial forks should not reuse the NM Billing name or any shop's branding.

## Contributing

This is a free, open source, non-profit project. You are welcome to fork it and build your own version at any time.

To contribute to **this** repository, read [CONTRIBUTING.md](CONTRIBUTING.md) and ask for permission first by email: **hariskhan.forwork@gmail.com**. Pull requests sent without approval may be closed without review.

## Author

Vibe coded by **Muhammad Haris** ([@hiharis](https://github.com/hiharis)).
