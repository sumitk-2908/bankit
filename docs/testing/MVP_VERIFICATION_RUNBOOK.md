# Bankit — MVP End-to-End Verification Runbook

This document provides a systematic, step-by-step verification guide for human QA and automated emulator testing of the Bankit MVP per **§18 Final MVP Definition**.

---

## 1. Prerequisites & Test Environment

- **Target OS**: Android 8.0 (API 26) through Android 15 (API 35).
- **Recommended Emulator**: Pixel 8 / Pixel 7 running API 34 or 35 with Google Play Services and Fingerprint / PIN configured in system settings.
- **Build Commands**:
  ```powershell
  # Build debug APK for local testing
  ./gradlew :app:assembleDebug

  # Install on connected device or emulator
  adb install -r app/build/outputs/apk/debug/app-debug.apk
  ```
- **Security Note regarding `FLAG_SECURE`**:
  Bankit enables `FLAG_SECURE` by default to prevent screen recording and task snapshot leaks. If taking screenshots via ADB during testing, either toggle off **Screen Protection** in `Settings -> Privacy Settings` or use ADB root/display capture commands.

---

## 2. Step-by-Step Verification Journeys

### Journey 1: Onboarding & Hardware-Backed Vault Creation

| Step | Action | Expected Output | Pass/Fail |
|---|---|---|---|
| 1.1 | Launch the app for the first time. | Onboarding screen displays explaining that the vault stays 100% on-device with zero network access. | [ ] |
| 1.2 | Tap **Create Local Vault**. | Android BiometricPrompt / Device Credential prompt appears ("Protect Bankit"). | [ ] |
| 1.3 | Authenticate with fingerprint or PIN. | SQLCipher 256-bit AES database is initialized and unlocked. The Home dashboard is displayed with empty initial state. | [ ] |
| 1.4 | Close/background the app and reopen after auto-lock timeout. | Locked screen is displayed ("Vault Locked"). Tap "Unlock Vault" -> Biometric authentication -> app unlocks. | [ ] |

---

### Journey 2: Multi-Account Management (Assets & Liabilities)

| Step | Action | Expected Output | Pass/Fail |
|---|---|---|---|
| 2.1 | Navigate to **Accounts** tab or tap **+ Add Account** on Home. | Add Account dialog opens. | [ ] |
| 2.2 | Create Account 1: Name: `HDFC Salary`, Type: `CHECKING`, Opening Balance: `₹50,000`. | Account appears under Assets with balance `₹50,000.00`. | [ ] |
| 2.3 | Create Account 2: Name: `SBI Savings`, Type: `SAVINGS`, Opening Balance: `₹30,000`. | Account appears under Assets with balance `₹30,000.00`. | [ ] |
| 2.4 | Create Account 3: Name: `ICICI Credit Card`, Type: `CREDIT_CARD`, Opening Balance: `₹10,000`. | Account appears under Liabilities with balance `₹10,000.00`. | [ ] |
| 2.5 | Create Account 4: Name: `Cash Wallet`, Type: `CASH`, Opening Balance: `₹2,000`. | Account appears under Assets with balance `₹2,000.00`. | [ ] |
| 2.6 | Check Net Worth on Home screen. | **Total Assets**: `₹82,000.00`, **Total Liabilities**: `₹10,000.00`, **Net Worth**: `₹72,000.00`. | [ ] |

---

### Journey 3: Core Transaction Ledger Semantics

| Step | Action | Expected Output | Pass/Fail |
|---|---|---|---|
| 3.1 | **Income**: Tap `+` -> Select `Income`, Amount: `₹80,000`, Account: `HDFC Salary`, Description: `Salary Credit`. | `HDFC Salary` balance updates to `₹1,30,000.00`. Home Monthly Income shows `₹80,000.00`. Net Worth increases to `₹1,52,000.00`. | [ ] |
| 3.2 | **Expense with Splits**: Tap `+` -> Select `Expense`, Amount: `₹5,000`, Account: `HDFC Salary`, Description: `Supermarket Shopping`. Add Split: `₹3,500` Groceries, `₹1,500` Utilities. | `HDFC Salary` balance updates to `₹1,25,000.00`. Monthly Spending shows `₹5,000.00`. Net Cash Flow shows `₹75,000.00`. | [ ] |
| 3.3 | **Internal Transfer**: Tap `+` -> Select `Transfer`, Amount: `₹20,000`, Source: `HDFC Salary`, Destination: `SBI Savings`. | `HDFC Salary` becomes `₹1,05,000.00`, `SBI Savings` becomes `₹50,000.00`. **Net Worth is unchanged (`₹1,47,000.00`)**. Monthly spending/income is unchanged. | [ ] |
| 3.4 | **Credit Card Payment**: Tap `+` -> Select `Card Payment`, Amount: `₹10,000`, Source: `HDFC Salary`, Destination: `ICICI Credit Card`. | `HDFC Salary` becomes `₹95,000.00`, `ICICI Credit Card` liability drops to `₹0.00`. **Net Worth is unchanged**. | [ ] |
| 3.5 | **Cash Withdrawal**: Tap `+` -> Select `Cash Withdrawal`, Amount: `₹2,000`, Source: `HDFC Salary`, Destination: `Cash Wallet`. | `HDFC Salary` becomes `₹93,000.00`, `Cash Wallet` becomes `₹4,000.00`. **Net Worth is unchanged**. | [ ] |
| 3.6 | **Refund**: Tap on an earlier expense -> Select `Record Refund`, Amount: `₹1,000`. | Monthly spending is netted down by `₹1,000.00`. Net Cash Flow increases by `₹1,000.00`. | [ ] |
| 3.7 | **Transaction Deletion**: Delete an expense in Timeline. | The deleted transaction disappears and the debited account balance is immediately restored. | [ ] |

---

### Journey 4: Home Dashboard & Timeline Verification

| Step | Action | Expected Output | Pass/Fail |
|---|---|---|---|
| 4.1 | **Mask / Reveal**: Tap `Mask` button on top bar. | All sensitive balances on Home, Accounts, and Timeline change to `••••••`. Tap `Reveal` -> balances re-appear. | [ ] |
| 4.2 | **Timeline Search**: Navigate to `Timeline` tab -> Enter query `Supermarket`. | Only the matching transaction is displayed in the list. | [ ] |
| 4.3 | **Category Filter**: Tap category chip `Food`. | Only transactions assigned or split into the Food category are shown. | [ ] |
| 4.4 | **Account Filter**: Tap account chip `HDFC Salary`. | Only transactions involving `HDFC Salary` are shown. | [ ] |

---

### Journey 5: Plan Screen (Budgets & Goals)

| Step | Action | Expected Output | Pass/Fail |
|---|---|---|---|
| 5.1 | Navigate to **Plan** tab -> Tap **+ Add Budget**. | Create Monthly Food Budget of `₹10,000.00`. | [ ] |
| 5.2 | Inspect Budget Card. | Spent amount reflects exact spending in Food category with progress bar and remaining amount. | [ ] |
| 5.3 | Tap **+ Add Goal**. | Create Emergency Fund Goal of `₹1,00,000.00` linked to `SBI Savings`. | [ ] |
| 5.4 | Inspect Goal Card. | Current amount reflects `₹50,000.00` (50% progress). | [ ] |

---

### Journey 6: Encrypted Backup & Cross-Device Restore

| Step | Action | Expected Output | Pass/Fail |
|---|---|---|---|
| 6.1 | Navigate to **Settings** -> Tap **Export Encrypted Backup**. | Dialog prompts for a strong recovery passphrase. Enter passphrase (e.g. `TestPassphrase#2026`). | [ ] |
| 6.2 | Export Backup. | Encrypted JSON envelope (`.bankit` / `.json`) is exported with AES-256-GCM + PBKDF2 authentication. Backup Freshness status updates to "Up to Date". | [ ] |
| 6.3 | **Simulate Fresh Install / New Device**: In Settings, tap **Reset Vault** or run `adb shell pm clear in.bankit.app.debug`. | App resets to initial Onboarding state. | [ ] |
| 6.4 | Tap **Restore From Backup** -> Paste / Select backup file and enter passphrase. | Vault is restored. All accounts, transactions, splits, budgets, and goals are restored 100% losslessly. | [ ] |
| 6.5 | Verify Home Net Worth and Balances. | Restored Net Worth, account balances, and cash flow numbers match pre-backup state exactly to the cent/paisa. | [ ] |
| 6.6 | **Negative Test**: Attempt restore with wrong passphrase. | Clear error is shown; no corrupted or partial state is committed. | [ ] |

---

### Journey 7: Security & Recovery Tools

| Step | Action | Expected Output | Pass/Fail |
|---|---|---|---|
| 7.1 | Navigate to **Settings** -> Tap **Run Database Integrity Check**. | Integrity report displays "OK" (zero corrupted pages). | [ ] |
| 7.2 | Tap **Run Recovery Drill** with exported backup and passphrase. | Drill confirms valid envelope structure, correct schema version, and account counts without touching database. | [ ] |
| 7.3 | Tap **Lock Vault**. | Vault is locked immediately. Unlocking requires biometric / device PIN authentication. | [ ] |
