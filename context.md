# Context, Glosarium & Varian Produk — Jajanane Apps

## Profil Sistem
- **Nama Aplikasi**: Jajanane Apps
- **Unit Usaha**: Jajanane Yan Riyanty (usaha kuliner & jajanan rumahan).
- **Penyimpanan Data**: SQLite terenkripsi penuh dengan **SQLCipher (AES-256)**.
- Lihat [`readme.md`](../readme.md) untuk panduan sistem, varian produk, roadmap, dan aturan bisnis inti.

## Varian Produk
1. **Versi Lite (Offline Standalone)**
   - 100% lokal di perangkat tanpa server pusat dan tanpa integrasi WhatsApp.
   - Dilengkapi **Chat Asisten / Text Parser** internal untuk input transaksi penjualan, pembuatan/cek stok WIP & BOM, serta simulasi/kalkulasi modal (**COGM/COGS**).
2. **Versi Full / Pro (Client-Server Lokal + Anti-Fraud)**
   - Arsitektur *client-server* lokal via jaringan lokal (perangkat server sebagai pusat database terenkripsi & pemrosesan; HP mobile sebagai *client*).
   - Mendukung multi-user role, *shift closing* wajib, validasi pelunasan bon/piutang, *audit trail*, dan *auto-screening* chat WhatsApp.

## Hak Akses Pengguna (Versi Full)
- **`admin` (Kasir / Penjaga Toko)**: Input transaksi penjualan harian dan wajib melakukan *shift closing*. Dilarang menghapus transaksi, mengubah master harga/resep, atau memanipulasi status pelunasan bon/piutang tanpa validasi sah.
- **`owner` (Bunda Yanti)**: Kontrol penuh atas master bahan baku, stok, WIP, resep/BOM, harga jual, perhitungan **COGM/COGS**, validasi bon, dan rekap operasional.
- **`reporter` (Pak Andy)**: Akses *read-only* untuk memantau omzet, pergerakan stok, selisih *shift*, dan *audit log*.

## Glosarium Istilah Baku
Gunakan nama tabel dan entitas berikut secara konsisten di kode, skema database, dan dokumentasi:

- **`raw_materials` (Bahan Mentah)**: Bahan dasar atau kemasan yang dibeli langsung (contoh: tepung, telur, daging, bumbu, mika kemasan).
- **`wip_items` (Work-in-Progress / Barang Setengah Jadi)**: Hasil olahan antara yang disimpan di kulkas/dapur (contoh: kulit risoles, adonan isian sosis solo, ragout, adonan martabak).
- **`wip_batches` (Batch Produksi WIP)**: Catatan setiap kali pembuatan batch WIP beserta *yield* (`qty_produced`), sisa stok batch (`qty_remaining`), `total_cost`, dan `unit_cost` yang dapat bervariasi antar-batch.
- **`wip_recipes` (Resep WIP)**: Komposisi kebutuhan `raw_materials` untuk menghasilkan satuan unit `wip_items`.
- **`products` (Produk Jadi)**: Item matang siap jual dengan `selling_price` yang diinput manual oleh Owner dan `stock_ready`.
- **`recipes` / BOM (Bill of Materials)**: Komposisi `wip_items` dan/atau `raw_materials` yang dibutuhkan untuk merakit 1 unit `products`.
- **`transactions` (Transaksi Penjualan)**: Catatan penjualan harian dari input manual (`manual`) maupun asisten teks (`chat_parser`) yang menyimpan *snapshot* harga jual & **COGM/COGS** saat transaksi terjadi.
- **`shifts` & `receivables` & `audit_logs`**: Tabel operasional Versi Full untuk rekonsiliasi kas *shift*, pencatatan bon/piutang pelanggan, dan jejak audit seluruh perubahan penting.