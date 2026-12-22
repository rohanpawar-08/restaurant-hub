# RestaurantHub V1.1 — Manual Smoke Test Runbook

This runbook outlines the end-to-end verification scenario for the current RestaurantHub V1.1 release. It covers both customer ordering and administrative fulfillment lifecycles, serviceability rules, order audit trails, reordering, sales reporting, and cancellation policies.

---

## 🎯 Smoke Test Scope & Prerequisites

- **Environment**: Localhost development (`SPRING_PROFILES_ACTIVE=dev`) or Staging Docker deployment (`SPRING_PROFILES_ACTIVE=prod`)
- **Backend URL**: `http://localhost:8080/api/v1` (or relative `/api/v1`)
- **Frontend URL**: `http://localhost:4200/` (or staging domain)
- **Database**: MySQL 8.0+ migrated to latest version (`V13__cleanup_test_categories_and_reassign_menu_items.sql`)
- **Payment Method**: **Cash on Delivery (COD)** only; online payment collection is not implemented.

---

## 📋 End-to-End Verification Scenario

### Phase 1: Customer Account & Authentication
1. **Customer Registration**:
   - Navigate to `/register`.
   - Submit: Name `Priya Sharma`, Email `priya.sharma@example.com`, Phone `9876543210`, Password `SecurePass123!`.
   - Verify HTTP 201 Created and the expected post-registration state for the current UI.
2. **Session & Anti-CSRF Verification**:
   - Inspect browser dev tools Application tab.
   - Verify `JSESSIONID` is issued with `HttpOnly` enabled.
   - Verify `XSRF-TOKEN` cookie is present.
3. **Customer Login**:
   - If logged out, go to `/login` and submit valid credentials.
   - Verify successful authentication and navbar updates with customer name.

### Phase 2: Catalog Browsing & Cart Management
4. **Browse Menu**:
   - Navigate to `/menu`.
   - Filter items by categories (e.g., Beverages, Starters, Main Course).
   - Verify active dishes show correct prices, vegetarian badges, and availability tags.
5. **Add Items to Cart**:
   - Add 2 quantities of "Paneer Butter Masala" and 1 "Garlic Naan".
   - Open Cart `/cart`. Verify item counts, line item calculations, subtotal, and tax/delivery fee preview.

### Phase 3: Saved Addresses & Serviceability
6. **Save Delivery Address**:
   - Navigate to `/profile` or proceed to `/checkout`.
   - Add new address: Flat 402, Sunshine Heights, MG Road, Pune, Maharashtra, PIN: `411001` (Serviceable).
   - Set as default address. Verify address persists in list.
7. **Serviceability Boundary Check**:
   - Change PIN to `999999` (non-serviceable test PIN).
   - Verify checkout displays warning: *"Delivery not available for PIN 999999. Please check serviceable locations."*
   - Change PIN back to `411001`. Verify checkout button is re-enabled.

### Phase 4: Checkout & COD Order Placement
8. **Place Order**:
   - On `/checkout`, verify:
     - Payment Method is preselected to **Cash on Delivery (COD)** (Online payments clearly indicated as *Coming Soon*).
     - Server-authoritative subtotal and delivery fee calculated.
   - Click **Place Order**.
   - Verify the Order Success page and human-readable order number.
9. **Inspect Delivery Snapshot**:
   - Verify order details preserve immutable recipient name, phone, full address, and ordered item prices.

### Phase 5: Customer Cancellation Checks (Negative & Positive)
10. **Positive Customer Cancellation (While CONFIRMED)**:
    - On a freshly placed test order in `CONFIRMED` status, click **Cancel Order**.
    - Provide reason: *"Ordered by mistake, re-ordering items."*
    - Verify order status updates immediately to `CANCELLED`.
    - Verify cancellation audit record is added with actor `CUSTOMER`.
11. **Negative Customer Cancellation (After PREPARING)**:
    - Place another order.
    - (Admin advances this order to `PREPARING` in Phase 6).
    - As customer, refresh `/orders/{id}`.
    - Verify **Cancel Order** button is disabled or hidden.
    - If attempted directly via API, verify HTTP 409 Conflict with message: *"This order can no longer be cancelled because preparation has started."*

### Phase 6: Admin Order Fulfillment Workflow
12. **Admin Authentication**:
    - Log in as admin (`admin@restauranthub.local` / configured admin credentials).
    - Navigate to `/admin/orders`.
13. **Order Status Progression Workflow**:
    - Locate the new active order (in `CONFIRMED` status).
    - Click **Start Preparing** -> Status transitions to `PREPARING` with server timestamp.
    - Click **Mark Ready** -> Status transitions to `READY`.
    - Click **Dispatch** -> Status transitions to `OUT_FOR_DELIVERY`.
    - Click **Mark Delivered** -> Status transitions to `DELIVERED`.
14. **Optimistic Locking Verification**:
    - Open the same order in two browser tabs.
    - In Tab 1, advance status.
    - In Tab 2, attempt to update status without refreshing.
    - Verify user-friendly warning: *"This order was updated by another user. Refresh and try again."*

### Phase 7: Customer Status History & Reorder
15. **Customer Audit Trail**:
    - Log back in as customer and view `/orders/{id}`.
    - Verify the status history shows the expected timestamped transitions: `CONFIRMED` -> `PREPARING` -> `READY` -> `OUT_FOR_DELIVERY` -> `DELIVERED`.
16. **Live Catalog Reorder**:
    - Click **Reorder** on the delivered order.
    - Verify live catalog prices and availability are checked against the active database catalog.
    - Items are re-added to cart with current prices, ready for checkout.

### Phase 8: Admin Dashboard & Sales Analytics
17. **Admin Sales & Analytics**:
    - Navigate to `/admin/dashboard`.
    - Verify Today's Orders, Total Revenue, and Active Orders cards reflect the placed and delivered order.
    - Verify **Top-Selling Items** table displays updated counts and revenue.
    - Verify **Sales Report** table shows daily sales aggregation with correct order count and gross sales.

---

## ✅ Smoke Test Sign-Off Checklist

- [ ] Customer registration, login, and session cookies verified
- [ ] Cart updates and calculations verified
- [ ] PIN serviceability check blocks out-of-area delivery
- [ ] COD order placed with immutable snapshot and human-readable order number
- [ ] Customer cancellation allowed in `CONFIRMED` and blocked once `PREPARING`
- [ ] Admin fulfillment transitions (`CONFIRMED` -> `PREPARING` -> `READY` -> `OUT_FOR_DELIVERY` -> `DELIVERED`)
- [ ] Audit trail reflects all status changes and responsible roles
- [ ] Reorder successfully checks live catalog prices
- [ ] Admin dashboard, top-selling items, and sales reports update correctly


## Portfolio Demo Safety

- Use a disposable local/staging database and non-production accounts.
- Do not place test orders in the live production database unless explicitly intended and clearly labeled.
- Do not publish customer names, phone numbers, addresses, session cookies, API keys, or database credentials in screenshots or recordings.
- The current customer status experience loads data over HTTP; do not describe it as push-based real-time tracking.
