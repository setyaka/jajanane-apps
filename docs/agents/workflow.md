# Workflow & Standar Eksekusi General Agent

> **Referensi utama**: Lihat [`readme.md`](../readme.md) untuk ringkasan sistem, varian produk, roadmap, dan aturan bisnis inti.

## 1. Sebelum Menulis atau Mengubah Kode
1. Baca `context.md` dan `docs/database-schema.md` agar nama tabel, kolom, dan istilah bisnis konsisten.
2. Periksa `docs/adr/0001-master-roadmap-and-architecture.md` serta ADR turunan yang aktif untuk memastikan tugas sesuai fase dan issue yang sedang dikerjakan.
3. Prioritaskan logika inti & pengujian di Fase 1–3 sebelum membangun tampilan visual penuh di Fase 4.

## 2. Standar Pengujian (Wajib di Fase 2 & Fase 3)
- Setiap penambahan atau perubahan *logic* pada konversi WIP, *batch costing*, kalkulasi COGM/COGS, atau *chat parser* wajib disertai **skenario uji coba (*test case*)** konkret (contoh input teks dapur/kasir, perubahan stok, dan hasil perhitungan modal/COGM/COGS).

## 3. Aturan Pembuatan ADR Turunan (`0002+`)
- Dokumentasikan keputusan teknis penting (strategi kunci SQLCipher, metode konsumsi batch WIP seperti FIFO/rata-rata tertimbang, protokol jaringan client-server lokal) ke file baru `docs/adr/000X-judul-keputusan.md`.
- Cantumkan header wajib:
  - `Status`: Proposed / Accepted / Superseded
  - `Mengacu pada`: `ADR 0001` (sebutkan Fase dan Issue terkait)

## 4. Penanganan Konflik & Scope Drift
- **Konflik Keputusan**: Jika permintaan baru bertentangan dengan keputusan di `ADR 0001` atau ADR turunan berstatus `Accepted`, **jangan mengubah aturan/kode secara diam-diam**. Tampilkan peringatan:
  `[KONFLIK ADR-000X]: <penjelasan konflik dan opsi penyelesaian>`
- **Lompat Fase**: Jika tugas meminta fitur dari fase berikutnya sebelum fondasi fase sebelumnya siap, beri tahu ketergantungannya terlebih dahulu sebelum mengeksekusi kode.