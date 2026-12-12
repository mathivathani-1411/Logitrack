# LogiTrack – Logistics and Shipment Tracking Management System

A full-stack starter application built with Spring Boot, React.js, and MySQL.

## Features
- JWT registration and login
- Roles: ADMIN, DELIVERY_AGENT (partner), AGENT (legacy), CUSTOMER
- Admin dashboard and shipment CRUD
- Assign delivery agents to shipments
- Agents update shipment delivery status
- Public shipment tracking by tracking number
- Tracking history stored in MySQL
- Partner portal with shipment, pickup, delivery, proof-of-delivery, history, notifications, and profile pages
- React frontend with login, registration, admin dashboard, partner workspace, shipment management, and tracking

## Shipment status workflow
Shipments are created with the `SHIPMENT_CREATED` status. An admin or the assigned delivery agent can advance a shipment one step at a time:
`SHIPMENT_CREATED` → `PICKED_UP` → `IN_TRANSIT` → `OUT_FOR_DELIVERY` → `DELIVERED`.

Each successful update is saved with its timestamp in the tracking history. Agents can update only shipments assigned to them; customers cannot change status. Existing shipments using the older `ORDER_CREATED` value remain readable and are presented as `SHIPMENT_CREATED`.
Partners record pickups and transit updates in the same workflow. Marking a parcel delivered from the partner portal requires a receiver name, signature image, and delivery photo. A failed delivery can only be recorded from `OUT_FOR_DELIVERY` and requires a reason. Proof images are kept outside the public web root (default: `${user.home}/.logitrack/uploads`) and served only through authenticated, ownership-checked endpoints.

The partner login opens dedicated pages for dashboard statistics/activity, assigned shipments with search and pagination, pickup and delivery queues, delivery history, notifications, and profile/password updates. Assignment, pickup, transit and delivery events use the existing `tracking_history` table. New `delivery_proofs` and `partner_notifications` tables and partner profile/shipment timestamp columns are created or updated by Hibernate on startup.

## Requirements
- Java 17+
- Maven 3.8+
- Node.js 18+
- MySQL 8+

## 1. Database setup
Run in MySQL Workbench:
```sql
CREATE DATABASE logitrack_db;
```

## 2. Backend setup
Set the database password and a long random JWT signing secret in your environment. For PowerShell:
```powershell
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "<your-mysql-password>"
$env:JWT_SECRET = "<a-random-secret-of-at-least-32-characters>"
```
`DB_USERNAME` defaults to `root`; `DB_PASSWORD` and `JWT_SECRET` are required. Do not commit real credentials or signing secrets.

From the `backend` folder:
```bash
mvn spring-boot:run
```
Or on Windows:
```powershell
.\mvnw.cmd spring-boot:run
```

Backend URL: http://localhost:8080

Default admin account (created automatically):
- Email: `admin@logitrack.com`
- Password: `Admin@123`

Change this password after first login. The default admin is created only when no admin account exists.

Default delivery partner account (created automatically):
- Email: `partner@logitrack.com`
- Password: `partner123`

Select **Delivery Partner** on the login page to sign in and open the partner dashboard. The seeded account is created only when its email does not already exist. Assign it a shipment from the Admin shipments page to see an assignment in its dashboard.

## 3. Frontend setup
From the `frontend` folder:
```bash
npm install
npm run dev
```
Frontend URL: http://localhost:5173

## 4. Demo flow
1. Sign in using the default admin account.
2. Create a shipment from the dashboard.
3. Register another account from the Register page (this creates a CUSTOMER).
4. To create a delivery partner account, use the admin-only endpoint:
   `POST http://localhost:8080/api/admin/agents`
   with JSON:
   ```json
   {"name":"Arun","email":"arun@logitrack.com","password":"Agent@123","phone":"9876543210"}
   ```
   Send the admin JWT as `Authorization: Bearer <token>`.
5. Assign the delivery partner to a shipment using the Assign Agent action.
6. Sign in using the Delivery Partner option and update the assigned shipment status.
7. Track the parcel from the Track page using its tracking number.

## API overview
- `POST /api/auth/register`
- `POST /api/auth/login`
- `GET /api/auth/me`
- `GET /api/shipments` (admin: all; agent: assigned; customer: own)
- `GET /api/shipments/assigned` (delivery partner: assigned shipments)
- `POST /api/shipments` (admin)
- `GET /api/shipments/{id}`
- `PUT /api/shipments/{id}` (admin)
- `DELETE /api/shipments/{id}` (admin)
- `PUT /api/shipments/{id}/assign/{agentId}` (admin)
- `PUT /api/shipments/{id}/status` (assigned agent or admin; advances one step)
- `GET /api/tracking/{trackingNumber}` (public)
- `GET /api/dashboard/stats` (admin)
- `GET /api/partner/dashboard` (partner statistics, performance, and recent activity)
- `GET /api/partner/notifications`, `PUT /api/partner/notifications/{id}/read`, `PUT /api/partner/notifications/read-all`
- `GET /api/partner/profile`, `PUT /api/partner/profile`, `PUT /api/partner/profile/password`
- `POST /api/partner/profile/photo`, `GET /api/partner/profile/photo` (private JPEG/PNG image)
- `POST /api/admin/announcements` (broadcast an announcement to delivery partners)
- `GET /api/shipments/{id}/activity` (admin or assigned delivery partner)
- `POST /api/shipments/{id}/delivery-proof` (multipart: `receiverName`, `signature`, `photo`, optional `remarks`; assigned partner, shipment must be `OUT_FOR_DELIVERY`)
- `GET /api/shipments/{id}/delivery-proof` and `GET /api/shipments/{id}/delivery-proof/{signature|photo}` (admin or assigned delivery partner)

To mark delivery failed, an assigned partner sends `PUT /api/shipments/{id}/status` with `{"status":"FAILED_DELIVERY","failureReason":"Receiver unavailable","location":"Destination"}`. Only Admin or the assigned partner can access shipment details/proof; Admin can see the failure reason in the shipment table.

The existing schema stores all account roles in `users` (customers and agents are identified by role), customer and agent assignments on `shipments`, and status events in `tracking_history`. Hibernate creates or updates these tables from the JPA entities.
On startup, the backend migrates `users.role`, `shipments.status`, and `tracking_history.status` to `VARCHAR(32)` so MySQL databases with the previous enum columns can store the new role and `SHIPMENT_CREATED` status.

## Notes
- This project implements shipment status tracking, not live GPS tracking.
- Live GPS requires a location-enabled mobile client/device and a map provider integration.
- For production deployment, configure a strong JWT secret, HTTPS, environment-based credentials, email verification, password reset, audit logging, and stronger validation.
