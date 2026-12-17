# system-architecture.md — Arsitektur Sistem Jajanane Apps

> **Referensi utama**: Lihat [`readme.md`](../../readme.md) untuk ringkasan sistem, varian produk, roadmap, dan aturan bisnis inti.

---

## 1. Gambaran Keseluruhan (High-Level Architecture)

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                           JAJANANE APPS ARCHITECTURE                        │
├─────────────────────────────────────────────────────────────────────────────┤
│                                                                             │
│  ┌──────────────┐     ┌──────────────┐     ┌──────────────┐               │
│  │   PRESENTATION LAYER                                  │               │
│  │              │     │              │     │              │               │
│  │  Android APK │     │  Web PWA     │     │  CLI/Script  │  (opsional)  │
│  │  (Lite/Full) │     │  (Future)    │     │  (Testing)   │               │
│  └──────┬───────┘     └──────┬───────┘     └──────┬───────┘               │
│         │                    │                    │                        │
│         └────────────────────┼────────────────────┘                        │
│                              ▼                                              │
│  ┌─────────────────────────────────────────────────────────────────────┐   │
│  │                    APPLICATION LAYER (Business Logic)               │   │
│  │  ┌─────────────┐ ┌─────────────┐ ┌─────────────┐ ┌─────────────┐   │   │
│  │  │ Chat Parser │ │ Core Engine │ │ Auth &      │ │ Reporting   │   │   │
│  │  │ / NLU       │ │ (WIP, COGM/COGS,│ │ Role Mgmt   │ │ Engine      │   │   │
│  │  │ (Text/AI)   │ │  BOM, Stock)│ │ (Full only) │ │ (Reports)   │   │   │
│  │  └─────────────┘ └─────────────┘ └─────────────┘ └─────────────┘   │   │
│  └─────────────────────────────────────────────────────────────────────┘   │
│                              │                                              │
│                              ▼                                              │
│  ┌─────────────────────────────────────────────────────────────────────┐   │
│  │                      DATA LAYER                                     │   │
│  │  ┌─────────────────────┐    ┌─────────────────────────────────┐    │   │
│  │  │ SQLite + SQLCipher  │    │ Sync / Replication (Versi Full) │    │   │
│  │  │ (AES-256 Encrypted) │◄───│ Local Network (Client-Server)   │    │   │
│  │  └─────────────────────┘    └─────────────────────────────────┘    │   │
│  └─────────────────────────────────────────────────────────────────────┘   │
│                              │                                              │
│                              ▼                                              │
│  ┌─────────────────────────────────────────────────────────────────────┐   │
│  │                    INFRASTRUCTURE LAYER                             │   │
│  │  ┌─────────────┐ ┌─────────────┐ ┌─────────────┐ ┌─────────────┐   │   │
│  │  │ Secure      │ │ AI/LLM      │ │ Network     │ │ Device      │   │   │
│  │  │ Storage     │ │ Engine      │ │ Stack       │ │ Hardware    │   │   │
│  │  │ (Keystore)  │ │ (Gemini/    │ │ (TCP/IP,    │ │ (Android)   │   │   │
│  │  │             │ │  llama.cpp) │ │  mDNS/Bonjour)           │   │   │
│  │  └─────────────┘ └─────────────┘ └─────────────┘ └─────────────┘   │   │
│  └─────────────────────────────────────────────────────────────────────┘   │
│                                                                             │
└─────────────────────────────────────────────────────────────────────────────┘
```

### 1.1 Prinsip Desain Arsitektur

| Prinsip | Deskripsi |
|---------|-----------|
| **Local-First** | Semua data dan pemrosesan utama berjalan di perangkat lokal (offline-capable) |
| **Security by Design** | Enkripsi SQLCipher (AES-256) wajib sejak inisialisasi; kunci di *secure storage* |
| **Separation of Concerns** | Pemisahan lapisan: Presentation → Application → Data → Infrastructure |
| **Phased Evolution** | Arsitektur mendukung evolusi: Lite (standalone) → Full (client-server) |
| **AI-Ready** | Lapisan aplikasi dirancang untuk integrasi AI/LLM (Gemini/llama.cpp) |
| **Audit-Ready** | Setiap perubahan sensitif Tercatat di `audit_logs` |

---

## 2. Technology Stack per Lapisan

### 2.1 Presentation Layer

| Komponen | Teknologi | Keterangan |
|----------|-----------|------------|
| **Android APK (Utama)** | Kotlin + Jetpack Compose / XML Views | Target Android 8+ (API 26+); Versi Lite & Full |
| **Chat Interface** | RecyclerView + Compose Chat Bubbles | Input teks natural, riwayat percakapan |
| **CLI / Test Scripts** | Kotlin Script / Gradle Tasks | Untuk pengujian Fase 2–3 (headless) |
| **Web PWA (Future)** | Kotlin/JS + Compose Multiplatform | Opsional, Fase 5+ |

### 2.2 Application Layer (Business Logic)

| Modul | Teknologi | Deskripsi |
|-------|-----------|-----------|
| **Core Engine** | Kotlin (Pure) | WIP conversion, batch costing, COGM/COGS calc, BOM, stock mgmt |
| **Chat Parser / NLU** | Kotlin + Regex + AI/LLM | Parsing perintah bahasa alami; dukungan Gemini/llama.cpp |
| **Auth & Role Mgmt** | Kotlin + Crypto | PIN/biometric, role-based access (admin/owner/reporter) |
| **Reporting Engine** | Kotlin + Apache POI / PDFBox | Laporan harian/bulanan, analisis stok, P&L |
| **Sync Engine (Full)** | Kotlin + Netty/Ktor | Client-server sync over LAN, conflict resolution |

### 2.3 Data Layer

| Komponen | Teknologi | Konfigurasi |
|----------|-----------|-------------|
| **Primary DB** | SQLite + SQLCipher 4.x | AES-256, PBKDF2-HMAC-SHA256, 256-bit key |
| **ORM / Access** | Room (SQLite) / Raw SQL | Room untuk type-safety; raw SQL untuk query kompleks |
| **Migration** | Room Migrations | Versioned schema migration |
| **Backup/Restore** | Custom + Android BackupManager | Encrypted backup to local/external storage |

### 2.4 Infrastructure Layer

| Komponen | Teknologi | Keterangan |
|----------|-----------|------------|
| **Secure Storage** | Android Keystore / StrongBox | Hardware-backed key storage untuk SQLCipher passphrase |
| **AI/LLM Engine** | **Gemini Nano** (on-device) / **llama.cpp** (GGUF) | Offline-first; cloud fallback opsional |
| **Network (Full)** | Ktor / Netty (TCP) + mDNS | Local discovery, TLS self-signed untuk LAN |
| **Logging** | Timber + Custom Audit Logger | Structured logging + tamper-evident audit logs |
| **DI / Container** | Koin / Hilt | Dependency injection |
| **Async / Coroutines** | Kotlin Coroutines + Flow | Reactive streams untuk UI & sync |

---

## 3. Arsitektur Database & Enkripsi

### 3.1 Skema Database (Ringkasan)

```
┌────────────────────────────────────────────────────────────────────────────┐
│                         SQLCIPHER ENCRYPTED DATABASE                       │
├────────────────────────────────────────────────────────────────────────────┤
│                                                                            │
│  CORE TABLES (Lite + Full)              FULL-ONLY TABLES                  │
│  ─────────────────────────              ─────────────────                  │
│  • raw_materials                         • users (roles, auth)            │
│  • wip_items                             • shifts (cash reconciliation)   │
│  • wip_batches                           • receivables (bon/piutang)      │
│  • wip_recipes                           • audit_logs (tamper-evident)    │
│  • products                              │                                 │
│  • recipes                               │                                 │
│  • transactions                          │                                 │
│                                                                            │
└────────────────────────────────────────────────────────────────────────────┘
```

### 3.2 Enkripsi SQLCipher

| Parameter | Nilai / Aturan |
|-----------|----------------|
| **Algoritma** | AES-256 CBC |
| **KDF** | PBKDF2-HMAC-SHA256, 256.000 iterasi (default SQLCipher 4) |
| **Page Size** | 4096 bytes |
| **HMAC** | Per-page HMAC-SHA256 untuk integritas |
| **Passphrase Source** | Android Keystore (hardware-backed) → derive key via PBKDF2 |
| **Key Rotation** | Mendukung rekey (`PRAGMA rekey`) saat ganti passphrase |

### 3.3 Manajemen Kunci

```
┌─────────────────────────────────────────────────────────────────┐
│                    KEY MANAGEMENT FLOW                          │
├─────────────────────────────────────────────────────────────────┤
│                                                                 │
│  1. User Login (PIN/Biometric)                                  │
│         │                                                       │
│         ▼                                                       │
│  2. Android Keystore: Retrieve/Generate Master Key              │
│         │   (RSA/ECC key pair, hardware-backed)                 │
│         ▼                                                       │
│  3. Derive SQLCipher Passphrase = HMAC-SHA256(master_key, salt) │
│         │   (salt disimpan di SharedPreferences, non-secret)    │
│         ▼                                                       │
│  4. Open SQLite Connection dengan Passphrase                    │
│         │                                                       │
│         ▼                                                       │
│  5. All DB Operations Encrypted Transparently                   │
│                                                                 │
└─────────────────────────────────────────────────────────────────┘
```

**Aturan Keamanan Kunci:**
- ❌ Tidak pernah hardcode passphrase di kode/git
- ❌ Tidak log passphrase di logcat/file
- ✅ Passphrase hanya ada di memori saat DB terbuka
- ✅ Auto-lock DB saat app background > 5 menit (hapus passphrase dari memori)
- ✅ Biometric/PIN required untuk unlock

---

## 4. Arsitektur Client-Server (Versi Full)

### 4.1 Topologi Jaringan

```
┌────────────────────────────────────────────────────────────────────────────┐
│                        LOCAL NETWORK (Wi-Fi LAN)                           │
├────────────────────────────────────────────────────────────────────────────┤
│                                                                            │
│   ┌─────────────────────┐         ┌─────────────────────┐                 │
│   │      SERVER         │         │      CLIENT 1       │                 │
│   │  (Tablet/PC Utama)  │◄───────►│  (HP Kasir - admin) │                 │
│   │                     │  TLS    │                     │                 │
│   │ • SQLite+SQLCipher  │  (mTLS) │ • Local UI Cache    │                 │
│   │ • Sync Engine       │         │ • Offline Queue     │                 │
│   │ • AI Engine         │         │ • Auth Token        │                 │
│   │ • Auth Service      │         └─────────────────────┘                 │
│   │ • mDNS Advertise    │                    │                            │
│   └──────────┬──────────┘                    │                            │
│              │                               ▼                            │
│              │         ┌─────────────────────┐                           │
│              └────────►│      CLIENT 2       │                           │
│                        │  (HP Owner - owner) │                           │
│                        │                     │                           │
│                        │ • Full Access UI    │                           │
│                        │ • Report Dashboard  │                           │
│                        └─────────────────────┘                           │
│                                                                            │
└────────────────────────────────────────────────────────────────────────────┘
```

### 4.2 Protokol Komunikasi

| Aspek | Implementasi |
|-------|--------------|
| **Transport** | TCP/TLS 1.3 (self-signed CA, pinning cert) |
| **Discovery** | mDNS/Bonjour (`_jajanane._tcp.local`) |
| **Serialisasi** | Protocol Buffers (protobuf) / JSON (fallback) |
| **Auth** | Mutual TLS + Token JWT (short-lived, refresh via server) |
| **Sync Model** | Event-based (append-only log) + Periodic full-snapshot |
| **Conflict Resolution** | Server-wins untuk master data; Client-wins untuk transaksi lokal (dengan audit) |

### 4.3 Arsitektur Server (Perangkat Utama)

```
┌─────────────────────────────────────────────────────────────────┐
│                      SERVER COMPONENTS                          │
├─────────────────────────────────────────────────────────────────┤
│                                                                 │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐          │
│  │  Sync        │  │  Auth &      │  │  AI Engine   │          │
│  │  Coordinator │  │  Role Service│  │  (Gemini/    │          │
│  │  (Event Log) │  │  (JWT, mTLS) │  │   llama.cpp) │          │
│  └──────┬───────┘  └──────┬───────┘  └──────┬───────┘          │
│         │                 │                 │                   │
│         └─────────────────┼─────────────────┘                   │
│                           ▼                                     │
│              ┌────────────────────────┐                         │
│              │   SQLCipher Database   │                         │
│              │   (Single Writer)      │                         │
│              └────────────────────────┘                         │
│                                                                 │
└─────────────────────────────────────────────────────────────────┘
```

### 4.4 Arsitektur Client (HP Mobile)

```
┌─────────────────────────────────────────────────────────────────┐
│                       CLIENT COMPONENTS                         │
├─────────────────────────────────────────────────────────────────┤
│                                                                 │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐          │
│  │  Local UI    │  │  Offline     │  │  Sync Client │          │
│  │  (Compose)   │  │  Queue       │  │  (Retry,     │          │
│  │              │  │  (SQLite     │  │   Backoff,   │          │
│  │              │  │   cache)     │  │   Conflict)  │          │
│  └──────┬───────┘  └──────┬───────┘  └──────┬───────┘          │
│         │                 │                 │                   │
│         └─────────────────┼─────────────────┘                   │
│                           ▼                                     │
│              ┌────────────────────────┐                         │
│              │   Local SQLCipher DB   │  (Read replica / cache) │
│              │   (Optional, Full)     │                         │
│              └────────────────────────┘                         │
│                                                                 │
└─────────────────────────────────────────────────────────────────┘
```

---

## 5. Integrasi AI/LLM (Gemini / llama.cpp)

### 5.1 Arsitektur AI Layer

```
┌────────────────────────────────────────────────────────────────────────────┐
│                           AI / LLM INTEGRATION                             │
├────────────────────────────────────────────────────────────────────────────┤
│                                                                            │
│  ┌─────────────────────────────────────────────────────────────────────┐   │
│  │                      AI ORCHESTRATOR (Kotlin)                       │   │
│  │  • Route request ke model yang tepat                                │   │
│  │  • Prompt engineering & context injection                           │   │
│  │  • Response parsing & validation                                    │   │
│  │  • Fallback chain: Cloud (Gemini) → llama.cpp → Gemini Nano (optional)       │   │
│  └─────────────────────────────────────────────────────────────────────┘   │
│                              │                                              │
│              ┌───────────────┼───────────────┐                             │
│              ▼               ▼               ▼                             │
│  ┌─────────────────┐ ┌─────────────────┐ ┌─────────────────┐             │
│  │  Cloud Gemini   │ │  llama.cpp      │ │  Gemini Nano    │             │
│  │  (Primary)      │ │  (Fallback)     │ │  (Optional)     │             │
│  │                 │ │                 │ │                 │             │
│  │ • Butuh Internet│ │ • 100% Offline  │ │ • 100% Offline  │             │
│  │ • Full Capability│ │ • Model ~1-4GB  │ │ • Model ~1-2GB  │             │
│  │ • Auto-provisioned│ │ • Quantized     │ │ • Android AICore│             │
│  │   API Key       │ │   (Q4_K_M, etc) │ │ • Limited Ctx   │             │
│  └─────────────────┘ └─────────────────┘ └─────────────────┘             │
│                                                                            │
└────────────────────────────────────────────────────────────────────────────┘
```

### 5.2 Use Cases AI per Fase

| Fase | Use Case | Model Disarankan | Input | Output | Mode Default |
|------|----------|------------------|-------|--------|--------------|
| **Fase 1** | Generate DB Schema dari data existing (CSV/Excel) | Gemini (cloud) / llama.cpp | File data + prompt | SQL DDL + Room Entity | **Cloud** (auto-fallback ke server Gemini) |
| **Fase 2+** | Master Config: Analisis struktur, rekomendasi tabel/kolom baru | llama.cpp (local) | Skema saat ini + permintaan user | Migration SQL + Entity | **Local** (model sudah di-download) atau Cloud (fallback) |
| **Fase 3** | Chat Parser / NLU: Parsing bahasa alami → transaksi/WIP/stok | llama.cpp / Gemini Nano | Teks user (voice/text) | Structured Command (JSON) | **Cloud** (API key auto-provisioned) |
| **Fase 3+** | Prediksi Stok: Forecast kebutuhan bahan baku 7-30 hari | llama.cpp | History transaksi, resep, lead time | Rekomendasi pembelian | **Local** (offline) |
| **Fase 3+** | Rekomendasi Resep: Optimasi BOM berbasis margin/stok | llama.cpp | Harga bahan, stok, target margin | Resep alternatif | **Local** (offline) |
| **Fase 3-R** | Natural Language Reporting: "Laporan untung rugi bulan ini" | Gemini Nano | Query user + DB context | Report data / Chart config | **Cloud** (default) |
| **Fase 4+** | Master UI: Generate UI layout dari deskripsi | Gemini (cloud) | Deskripsi flow + design system | Compose/XML Layout | **Cloud** (default) |

**Keterangan Mode:**
- **Cloud**: Memakai Gemini API (default, butuh internet, auto-provisioned API key)
- **Local**: Memakai llama.cpp GGUF model (offline, butuh download model terlebih dahulu)
- **Fallback**: Jika mode dipilih gagal (model tidak ada / API error), sistem otomatis pindah ke mode alternatif

### 5.3 Prompt Engineering Patterns

```kotlin
// Contoh: System Prompt untuk Chat Parser
val SYSTEM_PROMPT_CHAT_PARSER = """
    Kamu adalah asisten Jajanane Apps untuk usaha kuliner rumahan.
    Parse input bahasa alami user ke JSON command terstruktur.
    
    Entitas yang dikenali:
    - raw_materials: bahan mentah (beli, stok, harga)
    - wip_items: barang setengah jadi (buat, cek stok)
    - products: produk jadi (jual, stok, harga jual)
    - transactions: penjualan harian
    
    Command types:
    - CREATE_WIP {wip_name, qty, raw_materials: [{name, qty, cost}]}
    - SELL_PRODUCT {product_name, qty, price_override?}
    - CHECK_STOCK {entity_type, name?}
    - CALC_COGM {product_name}
    - CREATE_RECIPE {product_name, components: [{type, name, qty}]}
    
    Aturan: selling_price SELALU manual oleh Owner. COGM/COGS otomatis.
    Output: HANYA JSON valid, tanpa penjelasan tambahan.
"""
```

### 5.4 Model Deployment Strategy

| Model | Format | Size | Deployment | Default Mode |
|-------|--------|------|------------|---------------|
| **Gemini API** (Cloud) | REST (JSON) | 0 MB | Automatic (API key auto-provisioned) | **Cloud** (default) |
| **llama.cpp** | GGUF (Q4_K_M, Q5_K_M) | 1.5–4 GB | Download on-demand (jika dipilih) | **Local** (opsional) |
| **Gemini Nano** | AICore (Android 14+) | ~1-2 GB | Via Google Play Services (AICore) | Optional |
| **Embedding** | GGUF / ONNX | ~100-300 MB | Untuk semantic search / RAG (opsional) | — |

**Mode Selection Rules (Default Behavior):**
1. **Default: Cloud** — Jika internet tersedia, gunakan Gemini API (API key auto-provisioned, tanpa input manual).
2. **Local (Optional)** — Jika model GGUF sudah di-download (cache), gunakan llama.cpp.
3. **Auto-fallback** — Jika mode Cloud gagal (offline), otomatis fallback ke model Local yang tersedia.
4. **Requirement untuk Local** — Model harus di-download terlebih dahulu (on-demand) melalui menu "Download AI Model".

**API Key Auto-Provisioning:**
- Pengguna **tidak perlu** input API key manual.
- Saat pertama kali membuka AI feature, app meminta akses ke Google Generative Language API (OAuth consent screen).
- Setelah konsensus, API key otomatis tersimpan di secure storage (DataStore/secure storage).
- Jika Google Play Services tidak tersedia (device non-Play), pengguna bisa memasukkan API key manual sebagai fallback (Settings > AI > API Key).

**Mode Default:** Cloud (Gemini API) adalah default. Local (llama.cpp) opsional — hanya aktif jika model GGUF sudah di-download melalui menu "Download AI Model". Jika model belum ada atau offline, sistem otomatis gunakan Cloud.

---

## 6. Alur Data & Komunikasi

### 6.1 Alur Transaksi Penjualan (End-to-End)

```
┌────────────────────────────────────────────────────────────────────────────┐
│                    TRANSACTION FLOW (SELL PRODUCT)                         │
├────────────────────────────────────────────────────────────────────────────┤
│                                                                            │
│  USER INPUT                                                                │
│  ┌────────────────────────────────────────────────────────────────────┐    │
│  │ "jual 5 risoles ayam 15000"  ◄── Voice/Text via Chat UI           │    │
│  └────────────────────────────┬──────────────────────────────────────┘    │
│                               │                                           │
│                               ▼                                           │
│  CHAT PARSER / NLU (AI)                                                 │
│  ┌────────────────────────────────────────────────────────────────────┐    │
│  │ INPUT: "jual 5 risoles ayam 15000"                                 │    │
│  │ OUTPUT JSON:                                                       │    │
│  │ {                                                                  │    │
│  │   "command": "SELL_PRODUCT",                                       │    │
│  │   "product_name": "risoles ayam",                                  │    │
│  │   "qty": 5,                                                        │    │
│  │   "price_override": 15000                                          │    │
│  │ }                                                                  │    │
│  └────────────────────────────┬──────────────────────────────────────┘    │
│                               │                                           │
│                               ▼                                           │
│  APPLICATION LAYER (Core Engine)                                         │
│  ┌────────────────────────────────────────────────────────────────────┐    │
│  │ 1. Lookup product_id dari products                                 │    │
│  │ 2. Validasi stok: products.stock_ready >= qty                      │    │
│  │ 3. Hitung COGM/COGS:                                               │    │
│  │    - Ambil recipe (BOM) untuk product_id                           │    │
│  │    - Untuk tiap komponen WIP:                                      │    │
│  │      * Pilih batch WIP (FIFO / weighted avg)                       │    │
│  │      * Hitung unit_cost batch                                      │    │
│  │    - Untuk raw_materials langsung: pakai last_unit_cost            │    │
│  │    - Total COGS = Σ(qty_per_unit × unit_cost)                      │    │
│  │ 4. Selling Price = price_override (manual) atau products.selling_price│
│  │ 5. Persist Transaction (DB):                                       │    │
│  │    INSERT INTO transactions (product_id, qty, unit_price,          │    │
│  │      unit_cogs, total_price, source='chat_parser', shift_id,       │    │
│  │      created_by, timestamp)                                        │    │
│  │ 6. Update Stok (Atomic Transaction):                               │    │
│  │    - products.stock_ready -= qty                                   │    │
│  │    - wip_batches.qty_remaining -= qty_used (per batch)             │    │
│  │    - wip_items.stock_qty = SUM(wip_batches.qty_remaining)          │    │
│  │    - raw_materials.stock_qty -= qty_used (jika pakai langsung)     │    │
│  │ 7. Audit Log: INSERT INTO audit_logs (action='SELL', ...)          │    │
│  └────────────────────────────┬──────────────────────────────────────┘    │
│                               │                                           │
│                               ▼                                           │
│  RESPONSE TO USER                                                         │
│  ┌────────────────────────────────────────────────────────────────────┐    │
│  │ "✅ Terjual 5 risoles ayam @15.000 | COGS: 8.500 | Margin: 6.500"  │    │
│  │ "Sisa stok risoles ayam: 12 pcs"                                   │    │
│  └────────────────────────────────────────────────────────────────────┘    │
│                                                                            │
│  (Versi Full: Sync ke Server → Broadcast ke Client lain)                  │
│                                                                            │
└────────────────────────────────────────────────────────────────────────────┘
```

### 6.2 Alur Produksi WIP (Batch Costing)

```
┌────────────────────────────────────────────────────────────────────────────┐
│                    WIP PRODUCTION FLOW (BATCH COSTING)                     │
├────────────────────────────────────────────────────────────────────────────┤
│                                                                            │
│  USER: "buat 50 kulit risoles pakai 2kg tepung 25000, 30 telur 45000"    │
│       │                                                                    │
│       ▼                                                                    │
│  PARSER → CREATE_WIP {wip_name: "kulit risoles", qty_produced: 50,       │
│   raw_materials: [{name:"tepung", qty:2, unit:"kg", cost:25000},         │
│                   {name:"telur", qty:30, unit:"butir", cost:45000}]}      │
│       │                                                                    │
│       ▼                                                                    │
│  CORE ENGINE:                                                              │
│  1. Validasi raw_materials stok cukup                                      │
│  2. total_cost = 25000 + 45000 = 70000                                     │
│  3. unit_cost = 70000 / 50 = 1400 per kulit                                │
│  4. DB Transaction (Atomic):                                               │
│     - INSERT wip_batches (wip_id, qty_produced=50, qty_remaining=50,      │
│       total_cost=70000, unit_cost=1400, created_at=now)                   │
│     - UPDATE wip_items SET stock_qty = stock_qty + 50                     │
│     - UPDATE raw_materials SET stock_qty = stock_qty - qty_used            │
│       (tepung -2kg, telur -30 butir)                                       │
│     - UPDATE raw_materials SET last_unit_cost = cost/qty (per item)        │
│     - INSERT audit_logs (action='CREATE_WIP_BATCH', detail_json=...)       │
│       │                                                                    │
│       ▼                                                                    │
│  RESPONSE: "✅ Batch kulit risoles #12 dibuat: 50 pcs @1.400/pcs"         │
│  "Total modal: 70.000 | Sisa tepung: 8kg | Sisa telur: 120 butir"        │
│                                                                            │
└────────────────────────────────────────────────────────────────────────────┘
```

### 6.3 Sinkronisasi Client-Server (Versi Full)

```
┌────────────────────────────────────────────────────────────────────────────┐
│                    SYNC FLOW (EVENT-BASED + SNAPSHOT)                      │
├────────────────────────────────────────────────────────────────────────────┤
│                                                                            │
│  SERVER (Source of Truth)                  CLIENT                         │
│  ─────────────────────────                  ──────                         │
│       │                                         │                          │
│       │  1. mDNS Advertise                      │                          │
│       │◄────────────────────────────────────────│                          │
│       │                                         │                          │
│       │  2. TLS Handshake + mTLS Auth           │                          │
│       │◄────────────────────────────────────────│                          │
│       │                                         │                          │
│       │  3. Client Register + Role Verify       │                          │
│       │◄────────────────────────────────────────│                          │
│       │                                         │                          │
│       │  4. Full Snapshot (Initial Sync)        │                          │
│       │────────────────────────────────────────►│                          │
│       │   (All tables, encrypted)               │                          │
│       │                                         │  5. Apply to Local DB    │
│       │                                         │                          │
│       │  6. Event Stream (Real-time)            │                          │
│       │────────────────────────────────────────►│  7. Apply Events         │
│       │   - INSERT/UPDATE/DELETE                │     (Conflict Resolve)   │
│       │   - Vector Clock / Lamport Timestamp    │                          │
│       │                                         │                          │
│       │  8. Client Local Changes (Offline)      │                          │
│       │◄────────────────────────────────────────│  9. Queue Events         │
│       │                                         │                          │
│       │  10. Reconnect → Flush Queue            │                          │
│       │◄────────────────────────────────────────│                          │
│       │                                         │                          │
│       │  11. Server Apply + Broadcast           │                          │
│       │     (Conflict: Server-wins master,      │                          │
│       │      Client-wins transaction + audit)   │                          │
│       │                                         │                          │
└────────────────────────────────────────────────────────────────────────────┘
```

---

## 7. Deployment & Operasional

### 7.1 Build Variants

| Variant | Application ID | Features |
|---------|----------------|----------|
| `liteDebug` | `com.jajanane.lite.debug` | Offline, Chat Parser, AI Local, No Sync |
| `liteRelease` | `com.jajanane.lite` | Production Lite |
| `fullDebug` | `com.jajanane.full.debug` | Client-Server, Multi-role, Anti-fraud, Sync |
| `fullRelease` | `com.jajanane.full` | Production Full |

### 7.2 Konfigurasi Gradle (Ringkas)

```kotlin
// build.gradle.kts (Module: app)
android {
    namespace = "com.jajanane"
    compileSdk = 34

    defaultConfig {
        minSdk = 26      // Android 8.0 (Oreo)
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"

        // SQLCipher
        externalNativeBuild {
            cmake { arguments "-DSQLCIPHER_ENABLE=ON" }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("release")
        }
    }

    flavorDimensions += "version"
    productFlavors {
        create("lite") {
            dimension = "version"
            applicationIdSuffix = ".lite"
            buildConfigField("boolean", "IS_FULL_VERSION", "false")
        }
        create("full") {
            dimension = "version"
            applicationIdSuffix = ".full"
            buildConfigField("boolean", "IS_FULL_VERSION", "true")
        }
    }
}

dependencies {
    // Core
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
    implementation("androidx.activity:activity-compose:1.8.2")
    implementation(platform("androidx.compose:compose-bom:2024.02.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    
    // Database: Room + SQLCipher
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    kapt("androidx.room:room-compiler:2.6.1")
    implementation("net.zetetic:android-database-sqlcipher:4.5.7") // AES-256
    
    // DI
    implementation("io.insert-koin:koin-android:3.5.3")
    
    // Network (Full only)
    fullImplementation("io.ktor:ktor-client-android:2.3.8")
    fullImplementation("io.ktor:ktor-client-tls:2.3.8")
    fullImplementation("io.ktor:ktor-serialization-kotlinx-json:2.3.8")
    
    // AI/LLM
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
    // llama.cpp via JNI (custom build)
    // Gemini Nano via AICore (Android 14+)
    
    // Serialization
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")
    
    // Testing
    testImplementation("org.junit.jupiter:junit-jupiter:5.10.2")
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.5.1")
}
```

### 7.3 Keamanan Rilis

- **App Signing**: Google Play App Signing (wajib)
- **ProGuard/R8**: Aktif di release, keep rules untuk SQLCipher JNI & Room
- **Network Security Config**: `cleartextTrafficPermitted=false`, cert pinning untuk server
- **Backup Rules**: `android:allowBackup="false"` untuk DB terenkripsi (backup manual via app)
- **Biometric Prompt**: `BiometricPrompt` API untuk unlock DB

---

## 8. Testing Strategy

| Layer | Framework | Coverage Target |
|-------|-----------|-----------------|
| **Unit (Core Engine)** | JUnit 5 + MockK | 90%+ (COGM/COGS, Batch Costing, Stock) |
| **Integration (DB)** | Room Testing + SQLCipher | 80%+ (Migration, Encryption) |
| **AI/NLU** | Custom Test Harness | 100+ test cases (parser accuracy) |
| **Sync (Full)** | Testcontainers + Ktor | Scenario-based (offline, conflict) |
| **UI** | Compose Testing + Espresso | Critical flows (sell, WIP, report) |
| **E2E** | Custom Script (CLI) | Full scenario per fase |

---

## 9. Referensi & Keterkaitan

| Dokumen | Deskripsi |
|---------|-----------|
| [`readme.md`](../../readme.md) | **Source of Truth** — Ringkasan sistem, varian, roadmap, aturan bisnis |
| [`context.md`](../../context.md) | Glosarium, varian produk, hak akses |
| [`docs/database-schema.md`](../database-schema.md) | Skema tabel lengkap (Lite & Full) |
| [`docs/adr/0001-master-roadmap-and-architecture.md`](../adr/0001-master-roadmap-and-architecture.md) | Roadmap 4 fase, pemetaan Issue #1–#8 |
| [`docs/agents/domain-cogm-cogs.md`](../agents/domain-cogm-cogs.md) | Aturan domain: 3 tahap produksi, WIP dinamis, COGM/COGS |
| [`docs/agents/data-security-and-antifraud.md`](../agents/data-security-and-antifraud.md) | SQLCipher, anti-fraud, role enforcement |
| [`docs/agents/workflow.md`](../agents/workflow.md) | Standar eksekusi agen, testing, ADR turunan |

---

## 10. Catatan Implementasi (Untuk Tim Dev)

### 10.1 Prioritas Fase 1 (MVP Database)
1. ✅ Setup project Android + SQLCipher + Room
2. ✅ Entity & DAO untuk 7 tabel core
3. ✅ Key management via Android Keystore
4. ✅ Migration strategy (Room)
5. ✅ Unit test COGM/COGS calculation logic (pure Kotlin, no Android)

### 10.2 Prioritas Fase 2 (Core Engine)
1. ✅ WIP Batch Costing Service (FIFO/Weighted Avg strategy → ADR 0003)
2. ✅ BOM/Recipe Engine (Recursive COGM/COGS calculation)
3. ✅ Stock Mutation Service (Atomic transactions)
4. ✅ Comprehensive test cases (JSON fixtures)

### 10.3 Prioritas Fase 3 (Chat Parser + AI)
1. ✅ Regex-based parser (baseline, no AI)
2. ✅ llama.cpp integration (JNI wrapper)
3. ✅ Prompt engineering & evaluation harness
4. ✅ Fallback chain implementation

### 10.4 Prioritas Fase 4 (Full Version)
1. ✅ Ktor Server + mDNS Discovery
2. ✅ Sync Protocol (Protobuf + Event Log)
3. ✅ Auth (mTLS + JWT) & Role Enforcement
4. ✅ Anti-Fraud Module (Shift, Receivables, Audit)
5. ✅ Compose UI (Material 3, Adaptive Layout)

---

*Dokumen ini adalah living document. Setiap perubahan arsitektur signifikan wajib didokumentkan via ADR turunan (0002+) mengacu pada ADR 0001.*