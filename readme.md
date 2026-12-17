# Jajanane Apps

Aplikasi kasir, manajemen stok bahan baku & produk jadi, resep (BOM), barang setengah jadi (WIP), dan perhitungan **COGM/COGS** otomatis untuk usaha kuliner rumahan **Jajanane Yan Riyanty**.

---

## 📋 Pandaian Sistem

| Aspek | Detail |
|-------|--------|
| **Nama Aplikasi** | Jajanane Apps |
| **Unit Usaha** | Jajanane Yan Riyanty (usaha kuliner & jajanan rumahan) |
| **Penyimpanan Data** | SQLite terenkripsi penuh dengan **SQLCipher (AES-256)** |

---

## 🏗️ Varian Produk

### 1. Versi Lite (Offline Standalone)
- **100% lokal** di perangkat tanpa server pusat dan tanpa integrasi WhatsApp
- Dilengkapi **Chat Asisten / Text Parser** internal untuk input transaksi penjualan, pembuatan/cek stok WIP & BOM, serta simulasi/kalkulasi modal (**COGM/COGS**)
- **Fasilitas AI/LLM**: Memungkinkan integrasi model bahasa (seperti Gemini) untuk pengiraman pola percakapan pengguna, prediksi kebutuhan bahan, atau otomatisasi transaksi lanjutan, tetap berjalan 100% offline pada device


### 2. Versi Full / Pro (Client-Server Lokal + Anti-Fraud)
- **Arsitektur client-server** lokal via jaringan lokal (perangkat server sebagai pusat database terenkripsi & pemrosesan; HP mobile sebagai client)
- Mendukung multi-user role, *shift closing* wajib, validasi pelunasan bon/piutang, *audit trail*, dan *auto-screening* chat WhatsApp
- **Fasilitas AI/LLM**: Chat berbasis AI (seperti integrasi Gemini) berfungsi melalui app untuk transaksi, pengecekan stok, dan konsultasi resep; hasil parsing disimpan ke server terenkripsi SQLCipher


---

## 👥 Hak Akses Pengguna (Versi Full)

| Role | Keterangan |
|------|------------|
| **admin** (Kasir / Penjaga Toko) | Input transaksi penjualan harian dan wajib melakukan *shift closing*. Dilarang menghapus transaksi, mengubah master harga/resep, atau memanipulasi status pelunasan bon/piutang tanpa validasi sah |
| **owner** (Bunda Yanti) | Kontrol penuh atas master bahan baku, stok, WIP, resep/BOM, harga jual, perhitungan **COGM/COGS**, validasi bon, dan rekap operasional |
| **reporter** (Pak Andy) | Akses *read-only* untuk memantau omzet, pergerakan stok, selisih *shift*, dan *audit log* |

---

## 📚 Glosarium Istilah Baku

Gunakan nama tabel dan entiti berikut secara konsisten di kode, skema database, dan dokumentasi:

| Entitas | Deskripsi |
|---------|-----------|
| **raw_materials** (Bahan Mentah) | Bahan dasar atau kemasan yang dibeli langsung (contoh: tepung, telur, daging, bumbu, mika kemasan) |
| **wip_items** (Work-in-Progress / Barang Setengah Jadi) | Hasil olahan antara yang disimpan di kulkas/dapur (contoh: kulit risoles, adonan isian sosis solo, ragout, adonan martabak) |
| **wip_batches** (Batch Produksi WIP) | Catatan setiap kali pembuatan batch WIP beserta *yield* (`qty_produced`), sisa stok batch (`qty_remaining`), `total_cost`, dan `unit_cost` yang dapat bervariasi antar-batch |
| **wip_recipes** (Resep WIP) | Komposisi kebutuhan `raw_materials` untuk menghasilkan satuan unit `wip_items` |
| **products** (Produk Jadi) | Item matang siap jual dengan `selling_price` yang diinput manual oleh Owner dan `stock_ready` |
| **recipes** / BOM (Bill of Materials) | Komposisi `wip_items` dan/atau `raw_materials` yang dibutuhkan untuk merakit 1 unit `products` |
| **transactions** (Transaksi Penjualan) | Catatan penjualan harian dari input manual (`manual`) maupun asisten teks (`chat_parser`) yang menyimpan *snapshot* harga jual & **COGM/COGS** saat transaksi terjadi |
| **shifts** & **receivables** & **audit_logs** | Tabel operasional Versi Full untuk rekonsiliasi kas *shift*, pencatatan bon/piutang pelanggan, dan jejak audit seluruh perubahan penting |

---

## 🔄 Alur Produksi 3 Tahap

1. **`raw_materials`**: Bahan mentah dan kemasan dibeli dan dicatat kuantitas serta `last_unit_cost`-nya
2. **`wip_items` & `wip_batches`**: Bahan mentah diolah menjadi barang setengah jadi (kulit risoles, adonan isian sosis solo, ragout, adonan martabak) dan disimpan sebagai stok dapur/kulkas
3. **`products` & `recipes`**: Produk matang dirakit dari komponen `wip_items` dan/atau `raw_materials` langsung

---

## 💰 Aturan Harga Jual & Kalkulasi COGM/COGS Otomatis

- **Harga Jual Manual**: `products.selling_price` **selalu diinput manual** oleh Owner. Sistem tidak boleh menimpa `selling_price` secara otomatis.
- **COGM (Cost of Goods Manufactured)** = Total modal produksi (bahan baku + kemasan + gas/listrik + upah dapur) ÷ jumlah kue yang dihasilkan. Digunakan untuk patokan harga jual agar tidak rugi.
- **COGS (Cost of Goods Sold)** = Biaya barang yang laku terjual = Jumlah kue terjual × COGM per kue. Kue yang belum laku dicatat sebagai stok/aset. Digunakan untuk menghitung laba kotor harian/bulanan.
- **Kalkulasi Otomatis**:
  - Setiap produksi batch WIP dicatat di `wip_batches` dengan `qty_produced` aktual (mengakomodasi perbedaan *yield* antar-masakan) dan `total_cost` dari bahan yang terpakai
  - Biaya satuan batch dihitung otomatis: $\text{unit\_cost} = \frac{\text{total\_cost}}{\text{qty\_produced}}$
  - Jangan mewajibkan pengguna menghitung COGM/COGS batch secara manual
  - **Bonus/Penambahan**: Bunda bisa menambahkan bonus (mis. beli 5 gratis 1) pada penjualan. COGS dihitung berdasarkan item yang benar-benar terjual (termasuk bonus), margin disesuaikan.
- **Snapshot Transaksi**: Setiap baris di `transactions` merekam harga dan modal pada waktu transaksi terjadi agar laporan historis tetap akurat saat harga bahan baku naik atau turun di kemudian hari

---

## 🛡️ Keamanan Data & Anti-Fraud

### 1. Enkripsi SQLCipher (Versi Lite & Full)
- File database SQLite operasional wajib menggunakan enkripsi **SQLCipher (AES-256)** sejak inisialisasi pertama agar tidak dapat dibuka secara manual memakai SQLite browser atau teks editor biasa
- Dilarang keras menyimpan *passphrase*, kunci enkripsi, atau token secara *hardcoded* di dalam kode sumber, repositori Git, atau log aplikasi
- Simpan dan ambil kunci enkripsi melalui *secure storage* bawaan perangkat

### 2. Protokol Anti-Fraud & Role Enforcement (Versi Full)

#### Pemisahan Hak Akses
- **admin** (kasir) hanya boleh mencatat transaksi masuk dan menutup *shift*. Blokir seluruh akses `DELETE` pada `transactions` serta blokir `UPDATE` pada master `products.selling_price`, `recipes`, `wip_recipes`, dan `raw_materials.last_unit_cost`
- **owner** memiliki akses penuh termasuk validasi pelunasan piutang/bon (`receivables`)
- **reporter** hanya memiliki akses baca (*read-only*)

#### Shift Closing Wajib (`shifts`)
- Setiap sesi kasir mencatat `opening_cash`, menghitung `expected_cash` dari transaksi tunai pada `shift_id` tersebut, dan mewajibkan input `actual_cash` saat penutupan untuk mencatat `discrepancy` (selisih kas)

#### Validasi Piutang / Bon (`receivables`)
- Perubahan status dari `unpaid` menjadi `paid_transfer` atau `paid_cash` wajib menyertakan `proof_ref` (referensi bukti transfer/setoran) dan identitas `settled_by` yang berwenang

#### Audit Trail (`audit_logs`)
- Setiap aksi sensitif (koreksi/pembatalan transaksi, perubahan harga jual/resep, penyesuaian stok manual, pelunasan piutang, dan penutupan *shift*) wajib dicatat di `audit_logs` lengkap dengan `user_id`, `role`, `timestamp`, dan `detail_json`

---

## 🗓️ Roadmap Pengembangan (4 Fase)

Seluruh pekerjaan teknis dan ADR turunan (`ADR 0002+`) wajib mengacu pada fase dan nomor issue berikut:

| Fase | Issue | Deskripsi |
|------|-------|-----------|
| **Fase 1** | #1 (`fase-1-db,versi-lite,security`) | Desain Skema Database SQLite & Enkripsi SQLCipher. Menyusun tabel `raw_materials`, `wip_items`, `wip_batches`, `wip_recipes`, `products`, `recipes`, dan `transactions`. Mengaktifkan enkripsi SQLCipher (AES-256). Import dari data yang ada; gunakan AI untuk generate database jika ada perubahan. |
| **Fase 2** | #2 (`fase-2-core,versi-lite,wip`) | Core Engine — Konversi Bahan Mentah ke WIP & Batch Costing. Konversi `raw_materials` -> `wip_items` serta pencatatan `wip_batches` untuk menangani variasi *yield* dan fluktuasi harga modal antar-batch. |
| | #3 (`fase-2-core,versi-lite,cogm-cogs`) | Core Engine — Perakit Produk Matang & Kalkulator COGM/COGS Otomatis. Kalkulasi COGM/COGS produk otomatis dari komponen WIP + bahan langsung, serta pemotongan stok WIP/bahan mentah saat transaksi produk matang dicatat. |
| **Fase 2+** | #3a (`fase-2-master-config,versi-lite,versi-full`) | Master Config — Manajemen tabel dan kolom dinamis; gunakan AI untuk analisis struktur database dan rekomendasi penambahan tabel/kolom (optional). |
| **Fase 3** | #4 (`fase-3-chat-test,versi-lite`) | Chat Asisten / Text Parser & Skenario Uji Coba. Parser perintah bahasa sehari-hari untuk membuat/cek WIP, mencatat penjualan (`source = chat_parser`), dan mengecek modal/COGM/COGS. |
| **Fase 3+** | #4a (`fase-3-ai,versi-lite,versi-full`) | Integrasi AI (Gemini/llama.cpp) ke Chat Asisten — NLU untuk parsing bahasa natural, prediksi stok, rekomendasi resep, dan percakapan transaksi via app Android; hasil tetap disimpan di DB terenkripsi SQLCipher. |

| **Fase 4** | #5 (`fase-4-ui,versi-lite`) | Full UI Aplikasi Mobile Versi Lite yang praktis untuk operasional dapur dan kasir. |
| | #6 (`versi-full,architecture`) | Arsitektur Client-Server Lokal & Multi-Role (`admin`, `owner`, `reporter`). |
| | #7 (`versi-full,anti-fraud`) | Modul Anti-Fraud, *Shift Closing* Wajib, Validasi Piutang/Bon & *Audit Trail*. |
| | #8 (`versi-full,whatsapp`) | Modul *Auto-Screening* Chat WhatsApp untuk pesanan masuk. |
| **Fase 4+** | #4b (`fase-4-master-ui,versi-full`) | Master UI — Konfigurasi tata letak dan desain antarmuka; dapat digunakan AI sebagai referensi desain/archetyp untuk pembaruan UI (optional). |
| **Fase 3+** | #4r (`fase-3-report,versi-lite,versi-full`) | Laporan & Riwayat — Menyimpan riwayat input transaksi dan menghasilkan *full report data* (laporan harian/bulanan, analisis stok, keuntungan/rugi) via APK Android. |

---

## 📄 Aturan Turunan ADR

- Setiap ADR baru (`0002`, `0003`, dst.) wajib mencantumkan header `Mengacu pada: ADR 0001 (Fase X / Issue #Y)`.
- Perubahan ruang lingkup fase atau penambahan fitur di luar 8 issue di atas wajib diperbarui di `ADR 0001` terlebih dahulu.

---

## 🛠️ Panduan Eksekusi Agen

1. **Sebelum Menulis atau Mengubah Kode**
    - Baca `context.md` dan `docs/database-schema.md` agar nama tabel, kolom, dan istilah bisnis konsisten
    - Periksa `docs/adr/0001-master-roadmap-and-architecture.md` serta ADR turunan yang aktif untuk memastikan tugas sesuai fase dan issue yang sedang dikerjakan
    - Prioritaskan logika inti & pengujian di Fase 1–3 sebelum membangun tampilan visual penuh di Fase 4

2. **Standar Pengujian (Wajib di Fase 2 & Fase 3)**
    - Setiap penambahan atau perubahan *logic* pada konversi WIP, *batch costing*, kalkulasi COGM/COGS, atau *chat parser* wajib disertai **skenario uji coba (*test case*)** konkret (contoh input teks dapur/kasir, perubahan stok, dan hasil perhitungan modal/COGM/COGS)

3. **Aturan Pembuatan ADR Turunan (`0002+`)**
    - Dokumentasikan keputusan teknis penting ke file baru `docs/adr/000X-judul-keputusan.md`
    - Cantumkan header wajib: `Status`: Proposed / Accepted / Superseded, `Mengacu pada`: `ADR 0001` (sebutkan Fase dan Issue terkait)

4. **Penanganan Konflik & Scope Drift**
    - **Konflik Keputusan**: Jika permintaan baru bertentangan dengan keputusan di `ADR 0001` atau ADR turunan berstatus `Accepted`, **jangan mengubah aturan/kode secara diam-diam**. Tampilkan peringatan: `[KONFLIK ADR-000X]: <penjelasan konflik dan opsi penyelesaian>`
    - **Lompat Fase**: Jika tugas meminta fitur dari fase berikutnya sebelum fondasi fase sebelumnya siap, beri tahu ketergantungannya terlebih dahulu sebelum mengeksekusi kode

---

## 📂 Struktur Dokumentasi

```
jajanane-apps/
├── agents.md          <- Panduan agen umum
├── context.md         <- Context, glosarium, dan varian produk
├── docs/
│   ├── database-schema.md  <- Skema database SQLite + SQLCipher
│   ├── architecture/
│   │   └── system-architecture.md  <- Arsitektur sistem lengkap (tech stack, DB, client-server, AI, data flow)
│   ├── adr/
│   │   └── 0001-master-roadmap-and-architecture.md  <- Roadmap induk (Source of Truth)
│   └── agents/
│       ├── domain-cogm-cogs.md       <- Aturan domain: produksi 3 tahap, WIP & COGM/COGS
│       ├── data-security-and-antifraud.md  <- Keamanan & anti-fraud
│       ├── workflow.md             <- Workflow & standar eksekusi
│       └── (file lain)
└── .github/
    ├── workflows/
    │   └── ci.yml              <- CI/CD Pipeline GitHub Actions
    └── issue_template/
        ├── sprint-task.md          <- Template tugas per sprint
        ├── fase-1-mvp-database.yml    <- Issue #1 Fase 1 MVP Database
        ├── fase-2-core-engine.yml     <- Issue #2 & #3 Fase 2 Core Engine
        ├── fase-3-chat-parser.yml     <- Issue #4 Fase 3 Chat Parser + AI
        └── fase-4-full-version.yml    <- Issue #5-8 Fase 4 Full Version
```

---

## 🔗 GitHub Issues & Commit Linking

### Status Issues (per ADR 0001)

| Issue | Fase | Template | Status | Deskripsi |
|-------|------|----------|--------|-----------|
| **#1** | Fase 1 | `fase-1-mvp-database.yml` | ✅ **Code Complete** | Database schema, SQLCipher, entities, DAOs, repositories, engines, DI, tests, CI |
| **#2** | Fase 2 | `fase-2-core-engine.yml` | 📝 Template ready | WIP Batch Costing Engine |
| **#3** | Fase 2 | `fase-2-core-engine.yml` | 📝 Template ready | BomRecipeEngine COGM/COGS |
| **#4** | Fase 3 | `fase-3-chat-parser.yml` | 📝 Template ready | Chat Parser & Testing |
| **#5** | Fase 4 | `fase-4-full-version.yml` | 📝 Template ready | Full UI Versi Lite |
| **#6** | Fase 4 | `fase-4-full-version.yml` | 📝 Template ready | Client-Server Architecture |
| **#7** | Fase 4 | `fase-4-full-version.yml` | 📝 Template ready | Anti-Fraud & Audit |
| **#8** | Fase 4 | `fase-4-full-version.yml` | 📝 Template ready | WhatsApp Auto-Screening |

> **Catatan**: Issues belum dibuat di GitHub. Buat manual via GitHub UI menggunakan template di `.github/ISSUE_TEMPLATE/`.

### Aturan Linking Commit ke Issue (Wajib)

Untuk memastikan CI `issue-coverage` job mendeteksi keterkaitan:

```bash
# Format commit message yang benar:
git commit -m "feat: implement WipBatchCostingEngine FIFO #2"
git commit -m "fix: handle zero yield in BomRecipeEngine #3"
git commit -m "test: add integration test for purchase->production->sale #1"
git commit -m "docs: update ADR 0002 for Fase 2 decisions #2 #3"
```

**Aturan:**
1. **Setiap commit** yang terkait issue wajib menyertakan `#nomor-issue` di akhir pesan
2. **Satu commit** bisa referensi multiple issues: `#2 #3`
3. **Branch naming**: `feature/issue-2-wip-costing`, `fix/issue-3-cogm-calculation`
4. **PR title**: `[#2] feat: WipBatchCostingEngine FIFO implementation`
5. CI `issue-coverage` job akan scan commit messages dan melaporkan issue yang ter-cover

### CI Pipeline (`.github/workflows/ci.yml`)

| Job | Trigger | Deskripsi |
|-----|---------|-----------|
| `gradle-validate` | push, PR | Compile Debug (lite/full) + core-engine |
| `core-engine-tests` | push, PR | Run 15+ unit tests (JVM, no Android) |
| `lint` | push, PR | Android Lint + ktlint |
| `issue-coverage` | push, PR | Scan commit messages untuk `#issue-number` |
| `security-scan` | push, PR | OWASP Dependency Check (fail CVSS ≥ 7) |
| `build-apk` | push to main | Build debug APK (lite & full) |
| `summary` | always | Overall pass/fail status |

---

## 📋 Panduan Membuat GitHub Issues (Manual)

Karena `gh` CLI belum terinstall, buat issue via GitHub Web UI:

1. Buka: `https://github.com/setyaka/jajanane-apps/issues/new/choose`
2. Pilih template sesuai fase:
   - **Fase 1 MVP Database** → untuk issue #1 (sudah complete, buat untuk tracking)
   - **Fase 2 Core Engine** → untuk issue #2 & #3
   - **Fase 3 Chat Parser + AI** → untuk issue #4
   - **Fase 4 Full Version** → untuk issue #5-8
3. Isi title: `[Fase X] Deskripsi Singkat`
4. Centang task-list yang relevan
5. Assign ke diri sendiri, add labels otomatis dari template
6. Submit

### Urutan Prioritas (per ADR 0001)

1. **Issue #1** (Fase 1) ✅ Done - create untuk tracking/closing
2. **Issue #2** (Fase 2) - WipBatchCostingEngine
3. **Issue #3** (Fase 2) - BomRecipeEngine COGM/COGS
4. **Issue #4** (Fase 3) - Chat Parser
5. **Issue #5** (Fase 4) - UI Versi Lite
6. **Issue #6** (Fase 4) - Client-Server
7. **Issue #7** (Fase 4) - Anti-Fraud
8. **Issue #8** (Fase 4) - WhatsApp Screening

---

## ⚠️ Aturan Baru: Setiap Step Harus Terhubung ke Issue & MD

**Wajib diperbarui saat ada rule/action baru:**

| Trigger | Aksi Wajib |
|---------|------------|
| Membuat commit baru | Tambah `#issue-number` di commit message |
| Menambah aturan/konvensi baru | Update `readme.md` section terkait + `agents.md` / `workflow.md` |
| Membuat ADR baru (`0002+`) | Update tabel roadmap di `readme.md` & `ADR 0001` |
| Menambah template issue | Update tabel di section "Status Issues" di atas |
| Menambah job CI | Update tabel "CI Pipeline" di atas |
| Menambah dependensi baru | Update `app/build.gradle.kts` + dokumentasikan di `readme.md` jika breaking |

> **Prinsip**: Documentation as Code — setiap perubahan teknis wajib tercermin di markdown terdekat.