# Privacy Policy for ShiftTrack Pro

**Last Updated:** November 3, 2026  
**Effective Date:** November 3, 2026  
**Application Name:** ShiftTrack Pro  
**Developer / Organization:** ShiftTrack Operations  
**Contact Email:** privacy@shifttrackpro.com (or work.ryan.wright@gmail.com)  
**Live Policy URL:** https://sites.google.com/view/shift-track-pro-master-policy/home  

---

## 1. Introduction

ShiftTrack Pro ("we", "us", or "our") provides a mobile workforce management, security patrol verification, and operational billing platform. We respect your privacy and are committed to protecting personal information collected through our Android application ("the App").

This Privacy Policy explains what information we collect, how we use it, how it is stored, and your rights concerning your personal data in full compliance with Google Play Developer Program policies.

---

## 2. Information We Collect and Why

### A. Location Information (Geofencing & Verification)
* **What We Collect:** High-accuracy foreground GPS coordinates (latitude and longitude) at the moment of clock-in and clock-out.
* **Why We Collect It:** Location data is collected strictly to verify that security guards and field personnel are physically present within the pre-defined geofenced perimeter (typically 100–250 meters) of their assigned worksite.
* **Background Tracking:** The App **does NOT track your location continuously in the background**. GPS telemetry is accessed only when performing explicit shift actions (Clock In / Clock Out).

### B. Camera and Photos (Patrol Evidence)
* **What We Collect:** Work verification photos snapped or uploaded by field personnel during active patrol shifts.
* **Why We Collect It:** To provide visual audit proof of facility inspections, patrol checkpoints, and incident documentation.
* **Access Control:** Photos are stored locally and only viewable by authorized administrators and the designated corporate client assigned to that worksite.

### C. User Account & Profile Credentials
* **What We Collect:** Full name, username, password credentials, business email address, contact phone number, and assigned user role (`ADMIN`, `EMPLOYEE`, or `CLIENT`).
* **Why We Collect It:** Account authentication, role-based access control, timesheet attribution, and communication.

### D. Financial and Invoicing Data
* **What We Collect:** Hourly bill rates, verified shift hours, client company profiles, billing addresses, invoice totals, and payment status.
* **Why We Collect It:** Generating timesheet summaries, payroll CSV exports, and downloadable PDF billing invoices for clients.
* **Wage Privacy:** Employee hourly wage rates are strictly isolated and protected by an AES-256 PIN Security Vault. Corporate clients cannot view internal wage rates or employee compensation data.

### E. Device Storage & Downloaded Documents
* **What We Collect / Access:** Public device storage (`/Download/ShiftTrack/`) via Android's Scoped Storage `MediaStore` API.
* **Why We Access It:** To save generated Timesheet and Invoice PDF documents and CSV payroll reports directly onto your device for offline access and printing.

### F. Invitation & Deep Link Tokens
* **What We Process:** Secure, time-limited invitation tokens (`shifttrack://invite?code=...`) used to onboard staff and clients remotely.

---

## 3. How We Use and Share Information

* **Operational Delivery:** To facilitate shift scheduling, attendance verification, patrol audit reviews, and invoice generation.
* **No Sale of Personal Data:** We **NEVER** sell, rent, trade, or monetize your personal information, location coordinates, or patrol photos to third-party data brokers or marketing services.
* **No Third-Party Advertising:** ShiftTrack Pro contains **no advertisements, ad trackers, or ad SDKs**.
* **Role-Based Isolation:**
  * **Employees:** Can only view their own shifts, assignments, and proximity status.
  * **Corporate Clients:** Can only view approved billable hours, generated invoices, and verified patrol photos for their own contracted sites.
  * **Administrators:** Have master management privileges to verify shifts and configure sites.

---

## 4. Data Storage and Security

* **Local Data Storage:** The App stores primary operational data on-device using an encrypted SQLite database via Android Room.
* **AES-256 PIN Vault:** Sensitive financial ledgers and wage configurations require a 4-digit master security PIN.
* **Scoped Storage:** Exported PDFs are stored in the device's public `Downloads/ShiftTrack` directory using Android's standard Scoped Storage APIs without requiring broad external storage permissions.

---

## 5. Data Retention and Account Deletion (Google Play Compliance)

We retain your account profile, shift logs, and patrol photos only as long as necessary to fulfill operational, billing, and employment record-keeping obligations.

### How to Request Account and Data Deletion:
Users can request permanent deletion of their account credentials, shift histories, and associated photos at any time through either of the following methods:
1. **In-App Data Deletion Center:** Navigate to the in-app **Privacy Policy & Compliance Center** from the Login screen or top menu bar, select the **Data & Privacy Controls** tab, and tap **"Request Account & Data Deletion"**.
2. **Email Request:** Send an email to **privacy@shifttrackpro.com** (or **work.ryan.wright@gmail.com**) with the subject line *"Data Deletion Request - ShiftTrack Pro"* including your registered username and phone number.

Upon receiving your request:
* Your user credentials and account will be deactivated immediately.
* Personal identifiable records and associated photos will be purged from the database within thirty (30) business days, unless retention is mandated by applicable labor or tax accounting laws.

---

## 6. Permissions Utilized

The App requests the following Android runtime and install-time permissions:
* `android.permission.ACCESS_FINE_LOCATION`: Required to verify physical presence within the worksite geofence on clock-in.
* `android.permission.ACCESS_COARSE_LOCATION`: Approximate location fallback.
* `android.permission.CAMERA`: Allows capturing on-site patrol verification photos.
* `android.permission.INTERNET`: Required for deep link invitation validation and client updates.
* `android.permission.POST_NOTIFICATIONS`: Delivers system download alerts when timesheets and invoice PDFs finish exporting.

---

## 7. Children's Privacy

ShiftTrack Pro is an enterprise and business operations platform intended exclusively for adult employees, contractors, and corporate managers (age 18 and older). We do not knowingly collect or solicit personal information from children under 13.

---

## 8. Updates to This Privacy Policy

We may update this Privacy Policy from time to time to reflect operational or regulatory changes. Updated versions will be posted to our policy webpage at `https://sites.google.com/view/shift-track-pro-master-policy/home` and updated within the in-app Privacy Policy viewer.

---

## 9. Contact Us

If you have questions, feedback, or data privacy requests, please contact:

**ShiftTrack Operations**  
Email: **privacy@shifttrackpro.com** / **work.ryan.wright@gmail.com**  
Website: **https://sites.google.com/view/shift-track-pro-master-policy/home**  
Application: **ShiftTrack Pro (com.aistudio.shifttrack.vqmxpr)**
