# 24 MEMORY RECORD CAFE — Development Specification

## Confirmed product decisions
- Official brand name: **24 MEMORY RECORD CAFE**.
- One Android APK with public customer access and a protected staff area.
- Customers must not see a login page. App launch opens the public menu/home screen.
- Staff entry is one shared entry point with two separate role choices: **Business Admin** and **Delivery Boy**.
- Admin credentials: separate Admin ID and password.
- Delivery Boy credentials: separate Delivery Boy ID and password.
- Admin can create Delivery Boy accounts, assign/change their login IDs, reset passwords, block/unblock accounts, activate/deactivate accounts, and assign orders.
- Blocked Delivery Boy accounts must be denied login and new order assignments. Existing order history must be retained.
- Customer order status tracking and Delivery Boy location tracking are required.
- After delivery, customer can rate the Delivery Boy (1–5 stars), leave feedback, and submit a complaint.
- Admin can review ratings/complaints and manage Delivery Boy accounts.

## Required screens
1. Public customer home/menu, cart, checkout, order history/status (no customer login).
2. Staff entry screen with Business Admin and Delivery Boy options.
3. Admin login and secure password recovery.
4. Admin dashboard: menu/stock, orders, sales, delivery assignments, Delivery Boy management, ratings/complaints.
5. Delivery Boy login and dashboard: assigned orders, accept/pickup/delivered status, navigation/location sharing, ratings.
6. Customer order tracking and post-delivery rating/review.

## Security and backend requirements before production
- Do not use a hard-coded PIN or store plaintext passwords.
- Use Firebase Authentication (or equivalent) with server-enforced role-based access rules.
- Admin password recovery must use a verified recovery channel; do not reveal existing passwords.
- Delivery Boy password reset should issue a reset/temporary credential securely, not display a stored password.
- Block status and role permissions must be enforced by the backend, not only by hiding Android UI controls.
- Live GPS tracking requires location permission, explicit Delivery Boy consent while on an active delivery, and a shared backend. Customer app reads only the assigned order's permitted tracking data.
- Payment gateway, maps API key, Firebase project configuration, business contact/address, delivery zones/charges, and privacy policy are still required for a live deployment.

## Current source status (important)
This ZIP is the supplied Android starter project with the supplied cafe logo replaced by the new official logo. The existing `MainActivity.kt` is still a local/demo implementation: customer orders are not sent to a live server, the old admin PIN demo remains, and real staff authentication, Delivery Boy account management, backend order sync, GPS tracking, and ratings are **not implemented yet**. The APK included in the original archive is the original demo APK and is not a completed production build of the requirements above.
