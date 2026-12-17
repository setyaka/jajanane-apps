# database_schema.md — SQLite + SQLCipher (AES-256)

> **Referensi utama**: Lihat [`readme.md`](../readme.md) untuk ringkasan sistem, varian produk, roadmap, dan aturan bisnis inti.

## Tabel Utama (Versi Lite & Versi Full)
1. **`raw_materials`**: `id`, `name`, `unit`, `stock_qty`, `last_unit_cost`
2. **`wip_items`**: `id`, `name`, `unit`, `stock_qty`
3. **`wip_batches`**: `id`, `wip_id`, `qty_produced`, `qty_remaining`, `total_cost`, `unit_cost`, `created_at`
4. **`wip_recipes`**: `id`, `wip_id`, `raw_material_id`, `qty_per_wip_unit`
5. **`products`**: `id`, `name`, `selling_price`, `stock_ready`
6. **`recipes`**: `id`, `product_id`, `wip_id` (nullable), `raw_material_id` (nullable), `qty_per_product`
7. **`transactions`**: `id`, `timestamp`, `product_id`, `qty`, `unit_price`, `unit_cogs`, `total_price`, `source` (`manual` | `chat_parser`), `shift_id` (nullable di Lite), `created_by` (nullable di Lite)

## Tabel Tambahan Versi Full (Client-Server, Multi-Role & Anti-Fraud)
8. **`users`**: `id`, `name`, `role` (`admin` | `owner` | `reporter`), `pin_or_token_hash`, `active`
9. **`shifts`**: `id`, `admin_id`, `opened_at`, `closed_at`, `opening_cash`, `expected_cash`, `actual_cash`, `discrepancy`, `status` (`open` | `closed`)
10. **`receivables`**: `id`, `customer_name`, `amount`, `status` (`unpaid` | `paid_transfer` | `paid_cash`), `proof_ref`, `settled_by`, `settled_at`
11. **`audit_logs`**: `id`, `timestamp`, `user_id`, `role`, `action`, `entity_type`, `entity_id`, `detail_json`