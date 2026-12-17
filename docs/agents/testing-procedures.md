# Jajanane Apps — Testing Procedures

## 1. Unit Tests (Core Engine)

### 1.1 COGM/COGS Calculation Logic
| Metode | Framework | Contoh Kasus |
|--------|-----------|--------------|
| `calculateCogm(productId)` | JUnit 5 + MockK | - Validasi stok awal<br>- Kalkulasi BOM resep<br>- Update stok setelah produksi |
| `calculateUnitCost(batchQty, componentCosts)` | JUnit 5 | - FIFO costing strategy<br>- Weighted average costing |

**Contoh Test (`src/test/java/com/jajanane/core/EngineTest.kt`):**
```kotlin
@Test fun `COGM calculation for risoles ayam`() {
    // Setup: 1 batch WIP sudah dibuat (50 pcs, total cost 70.000)
    val wipBatch = WipBatch(id = 12, qtyProduced = 50, qtyRemaining = 50, totalCost = 70000)
    
    // When
    val cogm = engine.calculateCogm(wipBatch, product = "risoles ayam")
    
    // Then
    assertEquals(1400, cogm) // 70000 / 50
    verify(mockStock).decrease(rawMaterials, qtyUsed)
}
```

### 1.2 BOM / Recipe Engine
| Metode | Framework | Keterangan |
|--------|-----------|------------|
| `calculateBomCost(recipeId)` | JUnit 5 | Rekursif kalkulasi harga bahan mentah |
| `getRawMaterialCost(wipId)` | MockK | Ambil last_unit_cost per bahan |

### 1.3 Stock Mutation Service
| Metode | Framework | Kasus |
|--------|-----------|-------|
| `mutateStock(action, qty)` | Room Testing + SQLCipher | - Penjualan mengurangi stok<br>- Pembuatan WIP menambah stok WIP<br>- Pembelian menambah stok raw_materials |

---

## 2. Integration Tests (Database)

### 2.1 SQLCipher Encryption Test
```kotlin
@Test fun `encrypted DB opens with correct passphrase`() {
    val db = Room.databaseBuilder(applicationContext, AppDatabase::class.java, "test-db")
        .addMigrations(MIGRATION_1_2)
        .allowMainThreadQueries()
        .build()
    
    // Test insert & query terenkripsi
    dao.insert(Product(name = "test", sellingPrice = 15000, unitCogs = 8500))
    val product = dao.getProductByName("test")
    assertNotNull(product)
    assertEquals(15000, product.sellingPrice)
}
```

### 2.2 Room Migration Test
```kotlin
@RunWith(JUnit::class)
class MigrationTest {
    @Rule
    @JvmField
    val migrator = RoomTestRule.migrator(AppDatabase::class.java, 1, 2)
    
    @Test fun `migration adds new column`() {
        migrator.assertMigration(1, 2) { db ->
            db.executeQuery("SELECT * FROM new_table") // verifikasi schema baru
        }
    }
}
```

---

## 3. AI / NLU Tests (Phase 3)

### 3.1 Chat Parser Regex Baseline
| Input | Expected Output (JSON) |
|-------|----------------------|
| "jual 5 risoles ayam 15000" | `{"command":"SELL_PRODUCT","product_name":"risoles ayam","qty":5,"price_override":15000}` |
| "buat 50 kulit risoles pakai 2kg tepung 25000, 30 telur 45000" | `{"command":"CREATE_WIP","wip_name":"kulit risoles","qty_produced":50,"raw_materials":[{"name":"tepung","qty":2,"unit":"kg","cost":25000},{"name":"telur","qty":30,"unit":"butir","cost":45000}]}` |
| "check stock tepung" | `{"command":"CHECK_STOCK","entity_type":"raw_material","name":"tepung"}` |

**Test Harness:**
```kotlin
class ChatParserTest {
    private val parser = ChatParser()
    
    @DataProvider
    fun testData(): Array<Array<out Any>> =
        arrayOf(
            arrayOf("jual 5 risoles ayam 15000", jsonObject("SELL_PRODUCT", "risoles ayam", 5, 15000)),
            arrayOf("check stok telur", jsonObject("CHECK_STOCK", "telur", null, null))
        )
    
    @Test fun `parser accuracy > 95%`(first: String, expected: JsonObject) {
        val result = parser.parse(first)
        assertEquals(expected, result)
    }
}
```

### 3.2 AI/LLM Integration Test (Mock)
```kotlin
@Test fun `orchestrator routes to correct engine`() {
    val orchestrator = AiEngineOrchestrator()
    
    // Test: request untuk parsing bahasa alami → harus pakai Gemini API (cloud)
    val result = orchestrator.route("jual 3 piece kue", context = Fase.TAHAP_3)
    assertEquals(AiEngine.GEMINI_CLOUD, result.selectedEngine)
    assertNotNull(result.response)
}
```

### 3.3 Fallback Chain Test
```kotlin
@Test fun `fallback ke llama.cpp jika cloud unavailable`() {
    val orchestrator = AiEngineOrchestrator(
        enableCloud = false, // simulate no internet
        localModelPath = "/models/llama-2-13b.gguf"
    )
    
    val result = orchestrator.route("check stock tepung")
    assertEquals(AiEngine.LLAMA_CPP, result.selectedEngine)
    // Verifikasi response dari model lokal
    assertTrue(result.response.contains("stok tepung"))
}
```

---

## 4. Manual AI Testing (Post-Build)

### 4.1 Test Setup
1. Build aplikasi versi `fullRelease`
2. Install di device Android (minSdk 26+)
3. Pastikan device terkoneksi internet (untuk mode Cloud default)

### 4.2 Test Case: Fase 3 — Chat Parser via AI
**Langkah:**
1. Buka aplikasi → menu Chat
2. Masukkan input voice/text: `"jual 5 risoles ayam 15000"`
3. Verify:
   - JSON output muncul di logcat/Toast
   - Command terstruktur: `{"command":"SELL_PRODUCT","product_name":"risoles ayam","qty":5,"price_override":15000}`
   - Transaksi tercatat di database (cek tabel `transactions`)
   - Stok berkurang sesuai qty (cek tabel `products`)

**Expected Result:**
- AI mem-parsing teks → JSON valid
- Aplikasi melanjutkan ke Core Engine (validasi stok, hitung COGM/COGS)
- User menerima feedback: `"✅ Terjual 5 risoles ayam @15.000 | COGS: 8.500 | Margin: 6.500"`

### 4.3 Test Case: Fase 3 — Fallback ke Local (llama.cpp)
**Langkah:**
1. Matikan internet di device (Flight Mode ON)
2. Pastikan model GGUF sudah di-download (via menu "Download AI Model" sekali)
3. Masukkan input: `"check stock tepung"`
4. Verify:
   - System memilih engine llama.cpp (bukan cloud)
   - JSON output tetap valid dari model lokal
   - Response menunjukkan stok tersisa

### 4.4 Test Case: Fase 4 — Master UI Generate
**Langkah:**
1. Dari setting → AI → pilih "Generate UI Layout"
2. Deskripsi: `"Flow: Login → Home → Catatan Penjualan → Logout"`
3. Verify:
   - Compose layout di-generate sesuai deskripsi
   - Navigation antara screen sesuai alur
   - Material 3 components digunakan

### 4.5 Test Case: API Key Auto-Provisioning
**Langkah:**
1. Install aplikasi baru (tanpa konfigurasi AI sebelumnya)
2. Buka menu AI → sistem minta OAuth consent screen Google
3. Login dengan akun Google developer
4. Verify: API key tersimpan di Secure Storage (cek di Android Studio → Device File Explorer)
5. Matikan dan hidupkan kembali aplikasi → AI fitur tetap bekerja (key otomatis didownload dari secure storage)

**Fallback Manual:**
- Jika Google Play Services tidak ada: Settings > AI > "Masukkan API Key Manual"
- Input kunci dari Google AI Studio → app akan validasi dan simpan

---

## 5. E2E Testing (Custom Script)

### 5.1 Full Scenario per Fase
```bash
# Script: run-e2e-tests.sh
# Phase 1: Setup DB dari CSV
./gradlew connectedAndroidTest --tests "com.jajanane.test.Phase1Test"

# Phase 2: Core Engine + WIP Batch
./gradlew connectedAndroidTest --tests "com.jajanane.test.Phase2Test"

# Phase 3: Chat Parser + AI (dengan fallback)
./gradlew connectedAndroidTest --tests "com.jajanane.test.Phase3Test"

# Phase 4: Full Version (Server Sync + Anti-Fraud)
./gradlew connectedAndroidTest --tests "com.jajanane.test.Phase4Test"
```

### 5.2 Definition of Done (Per Test Case)
- [ ] Test case tertulis di `src/test/`
- [ ] Coverage target terpenuhi (90%+ core engine, 80%+ DB)
- [ ] Manual test dijalankan di device fisik
- [ ] AI fallback chain verified (cloud → llama.cpp → nano)
- [ ] API key auto-provisioning verified (tanpa manual input)
- [ ] Documentation diupdate (ADR turunan jika perlu)

---

## 6. Reporting

Setiap test run menghasilkan:
- **Unit test report:** `build/reports/tests/testDebugUnitTest.html`
- **Coverage report:** `build/reports/code-coverage/debug/debugCoverageReport.html`
- **AI test log:** `logs/ai-test-{timestamp}.json` (format: `{input, expectedEngine, actualEngine, success}`)

---

*Dokumen ini living document. Setiap tahap pengembangan membutuhkan penyesuaian test case baru sesuai fitur yang didevelop.*