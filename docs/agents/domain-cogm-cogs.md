# Domain Rules: 3-Stage Production, Dynamic WIP & COGM/COGS

> **Referensi Utama**: Lihat [`readme.md`](../readme.md) untuk ringkasan sistem, varian produk, roadmap, dan aturan bisnis inti.

## 1. Three-Stage Production Flow
1. **`raw_materials`**: Raw ingredients and packaging are purchased; quantity and `last_unit_cost` are recorded.
2. **`wip_items` & `wip_batches`**: Raw materials are processed into work-in-progress items (e.g., risoles skins, sosis solo filling, ragout, martabak batter) and stored as kitchen/fridge stock.
3. **`products` & `recipes`**: Finished goods are assembled from `wip_items` components and/or `raw_materials` directly.

## 2. Selling Price & Automatic COGM/COGS Calculation Rules
- **Manual Selling Price**: `products.selling_price` is **always entered manually** by the Owner. The system must never overwrite `selling_price` automatically.
- **Automatic Cost / COGM/COGS**:
  - Each WIP production batch is recorded in `wip_batches` with actual `qty_produced` (accommodating yield variations per cooking batch) and `total_cost` of materials consumed.
  - Unit cost per batch is calculated automatically: $\text{unit\_cost} = \frac{\text{total\_cost}}{\text{qty\_produced}}$.
  - Users must not be required to calculate batch COGS manually.
- **Transaction Snapshot**: Every row in `transactions` captures price and cost at the time of transaction so historical reports remain accurate when raw material prices change later.

## 3. Stock Integrity & Automatic Deduction
- When a `products` sale transaction is recorded (via `manual` or `chat_parser`), the system decrements `stock_ready` of the product or deducts component stock from `wip_batches` / `raw_materials` per the applicable recipe rules.
- Prevent stock from going negative without clear warnings; ensure `qty_remaining` on `wip_batches` always stays in sync with `wip_items.stock_qty`.