# ADR 0001: Master Roadmap, Arsitektur & Pemetaan Issue Jajanane Apps

- **Status:** Accepted
- **Peran:** Dokumen Induk (*Source of Truth*) untuk seluruh ADR turunan (`0002` dan seterusnya) serta eksekusi GitHub Issues.
- **Referensi utama**: Lihat [`readme.md`](../readme.md) untuk ringkasan sistem, varian produk, roadmap, dan aturan bisnis inti.

## 1. Konteks & Keputusan Arsitektur Inti
1. **Keamanan Database Lokal**: Seluruh data operasional disimpan dalam SQLite terenkripsi **SQLCipher (AES-256)** agar tidak dapat dibuka secara manual memakai SQLite browser atau teks editor biasa.
2. **Alur Produksi 3 Tahap & Batch Costing Dinamis**: Sistem memodelkan `raw_materials` -> `wip_items` (via `wip_batches`) -> `products`. **COGM (Cost of Goods Manufactured)** = Total modal produksi (bahan baku + kemasan + gas/listrik + upah dapur) ÷ jumlah kue yang dihasilkan. **COGS (Cost of Goods Sold)** = Jumlah kue terjual × COGM per kue. Kue yang belum laku dicatat sebagai stok/aset. Sistem menghitung COGM/COGS otomatis; Owner hanya input harga jual (`selling_price`). Bonus/penambahan (mis. beli 5 gratis 1) dihitung dalam COGS.
3. **Pemisahan Varian Lite vs Full**:
   - **Versi Lite** berjalan 100% offline standalone dengan *chat parser* internal.
   - **Versi Full** memperluas pondasi Lite menjadi arsitektur *client-server* lokal dengan 3 role (`admin`, `owner`, `reporter`), *anti-fraud*, dan *auto-screening* WhatsApp.

## 2. Roadmap Pengembangan (4 Fase) & Pemetaan GitHub Issues
Seluruh pekerjaan teknis dan ADR turunan (`0002+`) wajib mengacu pada fase dan nomor issue berikut:

### Fase 1: Fondasi Database Lokal & Enkripsi SQLCipher
- **Issue #1** (`fase-1-db,versi-lite,security`): Desain Skema Database SQLite & Enkripsi SQLCipher.
  - Menyusun tabel `raw_materials`, `wip_items`, `wip_batches`, `wip_recipes`, `products`, `recipes`, dan `transactions`.
  - Mengaktifkan enkripsi SQLCipher (AES-256) dan menyiapkan *project boilerplate* aplikasi mobile.
  - *(Rujukan untuk `ADR 0002`)*

### Fase 2: Core Engine (BOM, WIP Dinamis & Kalkulator COGM/COGS)
- **Issue #2** (`fase-2-core,versi-lite,wip`): Core Engine — Konversi Bahan Mentah ke WIP & Batch Costing.
  - Konversi `raw_materials` -> `wip_items` serta pencatatan `wip_batches` untuk menangani variasi *yield* dan fluktuasi harga modal antar-batch.
- **Issue #3** (`fase-2-core,versi-lite,cogm-cogs`): Core Engine — Perakit Produk Matang & Kalkulator COGM/COGS Otomatis.
  - Kalkulasi COGM/COGS produk otomatis dari komponen WIP + bahan langsung, serta pemotongan stok WIP/bahan mentah saat transaksi produk matang dicatat.
  - *(Rujukan untuk `ADR 0003`)*

### Fase 3: Chat Asisten / Text Parser & Uji Coba (Test)
- **Issue #4** (`fase-3-chat-test,versi-lite`): Chat Asisten / Text Parser & Skenario Uji Coba.
  - Parser perintah bahasa sehari-hari untuk membuat/cek WIP, mencatat penjualan (`source = chat_parser`), dan mengecek modal/COGM/COGS.
  - Uji coba langsung melalui CLI/skrip/editor di HP atau laptop sebelum masuk antarmuka visual penuh.
  - *(Rujukan untuk `ADR 0004`)*

### Fase 4: Full UI & Branching Versi Full
- **Issue #5** (`fase-4-ui,versi-lite`): Full UI Aplikasi Mobile Versi Lite yang praktis untuk operasional dapur dan kasir.
- **Issue #6** (`versi-full,architecture`): Arsitektur Client-Server Lokal & Multi-Role (`admin`, `owner`, `reporter`). *(Rujukan untuk `ADR 0005`)*
- **Issue #7** (`versi-full,anti-fraud`): Modul Anti-Fraud, *Shift Closing* Wajib, Validasi Piutang/Bon & *Audit Trail*. *(Rujukan untuk `ADR 0006`)*
- **Issue #8** (`versi-full,whatsapp`): Modul *Auto-Screening* Chat WhatsApp untuk pesanan masuk. *(Rujukan untuk `ADR 0007`)*

## 3. Aturan Turunan ADR
- Setiap ADR baru (`0002`, `0003`, dst.) wajib mencantumkan header `Mengacu pada: ADR 0001 (Fase X / Issue #Y)`.
- Perubahan ruang lingkup fase atau penambahan fitur di luar 8 issue di atas wajib diperbarui di `ADR 0001` terlebih dahulu.