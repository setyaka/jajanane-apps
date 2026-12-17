# Keamanan Data SQLCipher & Protokol Anti-Fraud

> **Referensi utama**: Lihat [`readme.md`](../readme.md) untuk ringkasan sistem, varian produk, roadmap, dan aturan bisnis inti.

## 1. Enkripsi SQLCipher (Versi Lite & Full)
- File database SQLite operasional wajib menggunakan enkripsi **SQLCipher (AES-256)** sejak inisialisasi pertama agar tidak dapat dibuka secara manual memakai SQLite browser atau teks editor biasa.
- Dilarang keras menyimpan *passphrase*, kunci enkripsi, atau token secara *hardcoded* di dalam kode sumber, repositori Git, atau log aplikasi.
- Simpan dan ambil kunci enkripsi melalui *secure storage* bawaan perangkat.

## 2. Protokol Anti-Fraud & Role Enforcement (Versi Full)
- **Pemisahan Hak Akses**:
  - `admin` (kasir) hanya boleh mencatat transaksi masuk dan menutup *shift*. Blokir seluruh akses `DELETE` pada `transactions` serta blokir `UPDATE` pada master `products.selling_price`, `recipes`, `wip_recipes`, dan `raw_materials.last_unit_cost`.
  - `owner` memiliki akses penuh termasuk validasi pelunasan piutang/bon (`receivables`).
  - `reporter` hanya memiliki akses baca (*read-only*).
- **Shift Closing Wajib (`shifts`)**:
  - Setiap sesi kasir mencatat `opening_cash`, menghitung `expected_cash` dari transaksi tunai pada `shift_id` tersebut, dan mewajibkan input `actual_cash` saat penutupan untuk mencatat `discrepancy` (selisih kas).
- **Validasi Piutang / Bon (`receivables`)**:
  - Perubahan status dari `unpaid` menjadi `paid_transfer` atau `paid_cash` wajib menyertakan `proof_ref` (referensi bukti transfer/setoran) dan identitas `settled_by` yang berwenang.
- **Audit Trail (`audit_logs`)**:
  - Setiap aksi sensitif (koreksi/pembatalan transaksi, perubahan harga jual/resep, penyesuaian stok manual, pelunasan piutang, dan penutupan *shift*) wajib dicatat di `audit_logs` lengkap dengan `user_id`, `role`, `timestamp`, dan `detail_json`.