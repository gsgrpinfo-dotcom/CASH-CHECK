const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_1";
const BOB_UID = "bob_uid_2";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function pastTime(msAgo = 1000) {
  return new Date(Date.now() - msAgo);
}

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("businesses").get()
  );
  await assertFails(
    unauth
      .collection("users")
      .doc(ALICE_UID)
      .collection("businesses")
      .doc("biz_1")
      .set({
        userId: ALICE_UID,
        name: "Unauthorized",
        openingBalancePaise: 0,
        openingBalanceDate: "2026-04-01",
        financialYear: "2026-2027",
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
  );
});

test("User settings: owner can create and update; cross-user and ghost fields fail", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastTime(5000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      dateFormat: "DD-MM-YYYY",
      currencyCode: "INR",
      currencySymbol: "₹",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      defaultBusinessId: "biz_1",
      updatedAt: pastTime(1000),
    })
  );

  // Cross-user read/write blocked
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bob.collection("users").doc(ALICE_UID).update({
      dateFormat: "YYYY-MM-DD",
      updatedAt: pastTime(500),
    })
  );

  // Ghost field blocked
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastTime(500),
    })
  );
});

test("Businesses: owner CRUD, opening balance quick update, cross-user denial, and @DocumentId guard", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastTime(10000);

  await assertSucceeds(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("businesses")
      .doc("biz_a")
      .set({
        userId: ALICE_UID,
        name: "Alpha Traders",
        address: "12 MG Road, Bengaluru",
        mobile: "+91 9876543210",
        openingBalancePaise: 5000000,
        openingBalanceDate: "2026-04-01",
        financialYear: "2026-2027",
        createdAt: created,
        updatedAt: created,
      })
  );

  // List query matching Kotlin BusinessRepository
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("businesses").get()
  );

  // Quick update opening balance
  await assertSucceeds(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("businesses")
      .doc("biz_a")
      .update({
        openingBalancePaise: 7500050,
        openingBalanceDate: "2026-04-01",
        updatedAt: pastTime(1000),
      })
  );

  // Reject @DocumentId `id` field inside payload
  await assertFails(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("businesses")
      .doc("biz_b")
      .set({
        id: "biz_b",
        userId: ALICE_UID,
        name: "Beta Retail",
        openingBalancePaise: 0,
        openingBalanceDate: "2026-04-01",
        financialYear: "2026-2027",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Reject immutable createdAt modification
  await assertFails(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("businesses")
      .doc("biz_a")
      .update({
        createdAt: pastTime(100),
        updatedAt: pastTime(100),
      })
  );

  // Reject Bob reading or writing Alice's business
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("businesses").get()
  );
  await assertFails(
    bob
      .collection("users")
      .doc(ALICE_UID)
      .collection("businesses")
      .doc("biz_a")
      .delete()
  );
});

test("Ledgers & Transactions: business isolation, positive amount validation, partial updates", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastTime(10000);

  // Create parent business first
  await assertSucceeds(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("businesses")
      .doc("biz_a")
      .set({
        userId: ALICE_UID,
        name: "Alpha Traders",
        openingBalancePaise: 100000,
        openingBalanceDate: "2026-04-01",
        financialYear: "2026-2027",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Ledger create fails if parent business does not exist
  await assertFails(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("businesses")
      .doc("nonexistent_biz")
      .collection("ledgers")
      .doc("led_1")
      .set({
        userId: ALICE_UID,
        businessId: "nonexistent_biz",
        name: "Sales",
        nameLower: "sales",
        openingBalancePaise: 0,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Valid ledger creation
  await assertSucceeds(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("businesses")
      .doc("biz_a")
      .collection("ledgers")
      .doc("led_sales")
      .set({
        userId: ALICE_UID,
        businessId: "biz_a",
        name: "Sales Account",
        nameLower: "sales account",
        openingBalancePaise: 0,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Valid Cash In transaction
  await assertSucceeds(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("businesses")
      .doc("biz_a")
      .collection("transactions")
      .doc("txn_1")
      .set({
        userId: ALICE_UID,
        businessId: "biz_a",
        ledgerId: "led_sales",
        ledgerName: "Sales Account",
        type: "CASH_IN",
        amountPaise: 250050,
        dateIso: "2026-12-01",
        narration: "Invoice #101 payment",
        sequenceOrder: 1733000000000,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Reject zero or negative amount
  await assertFails(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("businesses")
      .doc("biz_a")
      .collection("transactions")
      .doc("txn_zero")
      .set({
        userId: ALICE_UID,
        businessId: "biz_a",
        ledgerId: "led_sales",
        ledgerName: "Sales Account",
        type: "CASH_IN",
        amountPaise: 0,
        dateIso: "2026-12-01",
        sequenceOrder: 1733000000001,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Reject mismatched businessId in payload
  await assertFails(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("businesses")
      .doc("biz_a")
      .collection("transactions")
      .doc("txn_cross")
      .set({
        userId: ALICE_UID,
        businessId: "biz_b",
        ledgerId: "led_sales",
        ledgerName: "Sales Account",
        type: "CASH_IN",
        amountPaise: 1000,
        dateIso: "2026-12-01",
        sequenceOrder: 1733000000002,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Partial update on transaction (e.g. changing date & amount)
  await assertSucceeds(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("businesses")
      .doc("biz_a")
      .collection("transactions")
      .doc("txn_1")
      .update({
        ledgerId: "led_sales",
        ledgerName: "Sales Account",
        type: "CASH_IN",
        amountPaise: 300000,
        dateIso: "2026-11-28",
        narration: "Updated invoice #101",
        updatedAt: pastTime(1000),
      })
  );

  // Partial update of ledgerName on transaction when ledger renamed
  await assertSucceeds(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("businesses")
      .doc("biz_a")
      .collection("transactions")
      .doc("txn_1")
      .update({
        ledgerName: "Retail Sales",
        updatedAt: pastTime(500),
      })
  );

  // List queries matching Kotlin repositories
  await assertSucceeds(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("businesses")
      .doc("biz_a")
      .collection("ledgers")
      .get()
  );
  await assertSucceeds(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("businesses")
      .doc("biz_a")
      .collection("transactions")
      .get()
  );

  // Future timestamp rejected
  await assertFails(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("businesses")
      .doc("biz_a")
      .collection("transactions")
      .doc("txn_future_ts")
      .set({
        userId: ALICE_UID,
        businessId: "biz_a",
        ledgerId: "led_sales",
        ledgerName: "Sales Account",
        type: "CASH_OUT",
        amountPaise: 5000,
        dateIso: "2026-12-01",
        sequenceOrder: 1733000000003,
        createdAt: new Date(Date.now() + 60000),
        updatedAt: new Date(Date.now() + 60000),
      })
  );
});

test("Extended accounting modules: parties, accountLedgers, vouchers, settlements, balanced journalEntries, reminders", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastTime(10000);
  const bizRef = alice.collection("users").doc(ALICE_UID).collection("businesses").doc("biz_tax");

  await assertSucceeds(
    bizRef.set({
      userId: ALICE_UID,
      name: "TaxBazaar Advisory",
      openingBalancePaise: 500000,
      openingBankBalancePaise: 1200000,
      openingBalanceDate: "2026-04-01",
      financialYear: "2026-2027",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Debtor Party
  await assertSucceeds(
    bizRef.collection("parties").doc("party_1").set({
      userId: ALICE_UID,
      businessId: "biz_tax",
      partyType: "DEBTOR",
      name: "Sharma Hardware",
      nameLower: "sharma hardware",
      openingBalancePaise: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Account Ledger (SALES)
  await assertSucceeds(
    bizRef.collection("accountLedgers").doc("acc_gst").set({
      userId: ALICE_UID,
      businessId: "biz_tax",
      group: "SALES",
      name: "GST Return Filing",
      nameLower: "gst return filing",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid Credit/Partial Sale Voucher
  await assertSucceeds(
    bizRef.collection("vouchers").doc("v_sale_1").set({
      userId: ALICE_UID,
      businessId: "biz_tax",
      voucherType: "SALE",
      dateIso: "2026-12-01",
      partyId: "party_1",
      partyName: "Sharma Hardware",
      accountLedgerId: "acc_gst",
      accountLedgerName: "GST Return Filing",
      referenceNo: "INV-001",
      totalAmountPaise: 500000,
      initialPaidPaise: 200000,
      initialPaymentMode: "BANK",
      dueDateIso: "2026-12-15",
      reminderEnabled: true,
      sequenceOrder: 1733000000010,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject initialPaidPaise > totalAmountPaise
  await assertFails(
    bizRef.collection("vouchers").doc("v_bad").set({
      userId: ALICE_UID,
      businessId: "biz_tax",
      voucherType: "SALE",
      dateIso: "2026-12-01",
      partyId: "party_1",
      partyName: "Sharma Hardware",
      accountLedgerId: "acc_gst",
      accountLedgerName: "GST Return Filing",
      totalAmountPaise: 500000,
      initialPaidPaise: 600000,
      initialPaymentMode: "CASH",
      reminderEnabled: false,
      sequenceOrder: 1733000000011,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid Settlement Receipt
  await assertSucceeds(
    bizRef.collection("settlements").doc("set_1").set({
      userId: ALICE_UID,
      businessId: "biz_tax",
      settlementType: "RECEIPT",
      partyId: "party_1",
      partyName: "Sharma Hardware",
      voucherId: "v_sale_1",
      voucherRefNo: "INV-001",
      amountPaise: 150000,
      paymentMode: "CASH",
      dateIso: "2026-12-05",
      linkedCashTxnId: "txn_set_1",
      sequenceOrder: 1733000000012,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid Balanced Journal Entry (Debit == Credit)
  await assertSucceeds(
    bizRef.collection("journalEntries").doc("je_1").set({
      userId: ALICE_UID,
      businessId: "biz_tax",
      sourceModule: "SALE",
      sourceDocId: "v_sale_1",
      dateIso: "2026-12-01",
      totalDebitPaise: 500000,
      totalCreditPaise: 500000,
      summary: "Sale INV-001 - Sharma Hardware",
      linesText: "Dr Bank 2000.00 | Dr Sharma Hardware 3000.00 | Cr GST Return Filing 5000.00",
      sequenceOrder: 1733000000010,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject unbalanced Journal Entry (Debit != Credit)
  await assertFails(
    bizRef.collection("journalEntries").doc("je_unbalanced").set({
      userId: ALICE_UID,
      businessId: "biz_tax",
      sourceModule: "SALE",
      sourceDocId: "v_sale_1",
      dateIso: "2026-12-01",
      totalDebitPaise: 500000,
      totalCreditPaise: 400000,
      summary: "Unbalanced",
      linesText: "Invalid",
      sequenceOrder: 1733000000013,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid Reminder + Cross-user isolation
  await assertSucceeds(
    bizRef.collection("reminders").doc("rem_1").set({
      userId: ALICE_UID,
      businessId: "biz_tax",
      category: "RECEIVABLE",
      title: "Collect INV-001 balance",
      partyName: "Sharma Hardware",
      amountPaise: 300000,
      dueDateIso: "2026-12-15",
      reminderDateIso: "2026-12-14",
      reminderTime: "10:00",
      repeatFrequency: "NONE",
      status: "PENDING",
      linkedVoucherId: "v_sale_1",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("businesses").doc("biz_tax").collection("vouchers").get()
  );
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("businesses").doc("biz_tax").collection("reminders").get()
  );
});

