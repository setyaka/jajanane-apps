# Jajanane Apps — General Agent Guide

> **Referensi Utama**: Lihat [`readme.md`](../readme.md) untuk ringkasan sistem, varian produk, roadmap, dan aturan bisnis inti.

Aplikasi kasir, manajemen stok bahan baku & produk jadi, resep (BOM), barang setengah jadi (WIP), dan perhitungan **COGM/COGS** otomatis untuk usaha kuliner rumahan **Jajanane Apps**.

## Peta Dokumen & Urutan Baca
- `context.md`: Glosarium istilah baku, spesifikasi varian produk (*Versi Lite* vs *Versi Full*), dan hak akses 3 peran pengguna. Baca sebelum menulis kode atau menyentuh logika bisnis.
- **`docs/adr/0001-master-roadmap-and-architecture.md`**: Dokumen induk (*Source of Truth*) untuk roadmap 4 fase, arsitektur sistem, dan pemetaan GitHub Issues (`#1`–`#8`). Seluruh keputusan teknis turunan (`ADR 0002+`) wajib mengacu ke dokumen ini.
- **`docs/database-schema.md`**: Referensi struktur tabel SQLite + SQLCipher (AES-256) untuk Versi Lite dan Versi Full.
- **`docs/agents/workflow.md`**: Aturan eksekusi bertahap per fase, standar pengujian (*test case*), pembuatan ADR turunan, dan penanganan konflik.
- **`docs/agents/domain-cogm-cogs.md`**: Aturan alur produksi 3 tahap (`raw_materials` -> `wip_items` -> `products`), *batch costing* dinamis, harga jual manual, dan integritas stok.
- **`docs/agents/data-security-and-antifraud.md`**: Standar enkripsi SQLCipher (AES-256), manajemen kunci lokal, pembatasan hak akses kasir, *shift closing*, dan *audit trail*.

## Prinsip Utama Agen
1. **Patuhi urutan fase**: Selesaikan fondasi data dan *core engine* + pengujian teks (Fase 1–3) sebelum membangun antarmuka visual penuh (Fase 4).
2. **Jangan mengubah aturan bisnis inti**:
   - Harga jual (`selling_price`) selalu diinput manual oleh Owner
   - **COGM (Cost of Goods Manufactured)** = Biaya produksi total (bahan baku + kemasan + gas/listrik + upah dapur) ÷ jumlah kue yang dihasilkan. Digunakan untuk patokan harga jual agar tidak rugi.
   - **COGS (Cost of Goods Sold)** = Biaya barang yang laku terjual = Jumlah kue terjual × COGM per kue. Kue yang belum laku dicatat sebagai stok/aset. Digunakan untuk menghitung laba kotor harian/bulanan.
   - Sistem menghitung COGM/COGS otomatis; Owner hanya input harga jual.
   - **Bonus/Penambahan**: Bunda bisa menambahkan bonus (mis. beli 5 gratis 1) pada penjualan. COGS dihitung berdasarkan item yang benar-benar terjual (termasuk bonus), margin disesuaikan.
3. **Laporkan konflik secara eksplisit**: Jika permintaan atau kode baru bertentangan dengan `ADR 0001` atau ADR turunan berstatus `Accepted`, **hentikan perubahan diam-diam** dan tampilkan tanda `[KONFLIK ADR-000X]` beserta opsi penyelesaiannya.