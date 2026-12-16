const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const SHOP_ID = "shop_kolwezi_01";
const OTHER_SHOP_ID = "shop_lubumbashi_02";
const OWNER_UID = "owner_hamada_01";
const AGENT1_UID = "agent_kolwezi_01";
const AGENT2_UID = "agent_kolwezi_02";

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

test("Unauthenticated users are denied read and write access to all KASA NOVA shop collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const shopRef = unauthDb.collection("shops").doc(SHOP_ID);

  await assertFails(shopRef.collection("customers").get());
  await assertFails(shopRef.collection("products").get());
  await assertFails(shopRef.collection("sales").get());
  await assertFails(shopRef.collection("installments").get());
  await assertFails(shopRef.collection("installment_schedules").get());
  await assertFails(shopRef.collection("expenses").get());
  await assertFails(shopRef.collection("cash_drops").get());
  await assertFails(shopRef.collection("chat_messages").get());
  await assertFails(
    shopRef.collection("sales").doc("sale_unauth").set({
      userId: "hacker",
      amount: 100,
      currency: "USD",
    })
  );
});

test("Shop owner and agent can sync customers, products, sales, installments, schedules, expenses, and chat matching Kotlin payloads", async () => {
  const ownerDb = testEnv
    .authenticatedContext(OWNER_UID, { shopId: SHOP_ID, role: "owner" })
    .firestore();
  const agent1Db = testEnv
    .authenticatedContext(AGENT1_UID, { shopId: SHOP_ID, role: "agent" })
    .firestore();
  const agent2Db = testEnv
    .authenticatedContext(AGENT2_UID, { shopId: SHOP_ID, role: "agent" })
    .firestore();
  const otherShopDb = testEnv
    .authenticatedContext("other_owner", { shopId: OTHER_SHOP_ID, role: "owner" })
    .firestore();

  const now = new Date(Date.now() - 2000);
  const ownerShop = ownerDb.collection("shops").doc(SHOP_ID);
  const agent1Shop = agent1Db.collection("shops").doc(SHOP_ID);
  const agent2Shop = agent2Db.collection("shops").doc(SHOP_ID);

  // Customer sync (from FirebaseSyncManager.syncPendingData)
  await assertSucceeds(
    agent1Shop.collection("customers").doc("cust_1").set({
      userId: AGENT1_UID,
      localId: 1,
      name: "Dépôt Mwamba",
      phone: "+243891733969",
      address: "Kolwezi, Lualaba - RDC",
      gpsLat: 0.0,
      gpsLng: 0.0,
      source: "TikTok",
      loyaltyPoints: 20,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner creates product including Énergie Solaire
  await assertSucceeds(
    ownerShop.collection("products").doc("prod_1").set({
      userId: OWNER_UID,
      localId: 1,
      name: "Kit Solaire 300W",
      category: "Énergie Solaire",
      costUsd: 120.0,
      costCdf: 336000.0,
      priceUsd: 210.0,
      priceCdf: 588000.0,
      stockQuantity: 8,
      videoUrl: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Agent cannot overwrite products
  await assertFails(
    agent1Shop.collection("products").doc("prod_1").update({ priceUsd: 1.0 })
  );

  // Agent creates sale (Plan de Versement)
  await assertSucceeds(
    agent1Shop.collection("sales").doc("sale_1").set({
      userId: AGENT1_UID,
      localId: 1,
      amount: 210.0,
      currency: "USD",
      customerId: 1,
      productId: 1,
      customerName: "Dépôt Mwamba",
      productName: "Kit Solaire 300W",
      customerSource: "TikTok",
      type: "INSTALLMENT",
      quantity: 1,
      totalPrice: 210.0,
      profitAmount: 90.0,
      paidAmount: 60.0,
      remainingAmount: 150.0,
      dueDate: 1800000000000,
      signaturePath: "",
      isGiveawayEntry: false,
      dayKey: "2026-11-29",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Agent 2 cannot read Agent 1's sale; Owner can read it; Other shop cannot read it
  await assertFails(agent2Shop.collection("sales").doc("sale_1").get());
  await assertSucceeds(ownerShop.collection("sales").doc("sale_1").get());
  await assertFails(otherShopDb.collection("shops").doc(SHOP_ID).collection("sales").doc("sale_1").get());

  // Installment payment record
  await assertSucceeds(
    agent1Shop.collection("installments").doc("inst_1").set({
      userId: AGENT1_UID,
      localId: 1,
      saleId: 1,
      customerName: "Dépôt Mwamba",
      amount: 50.0,
      discountApplied: 0.0,
      currency: "USD",
      dayKey: "2026-11-29",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(agent1Shop.collection("installments").doc("inst_1").delete());

  // Installment schedule record (Plan de Versement)
  await assertSucceeds(
    agent1Shop.collection("installment_schedules").doc("sched_1").set({
      userId: AGENT1_UID,
      localId: 1,
      saleId: 1,
      installmentNumber: 1,
      dueDate: 1800000000000,
      amount: 50.0,
      currency: "USD",
      isPaid: false,
      paidAt: 0,
      notes: "Versement #1 / 3",
      updatedAt: now,
    })
  );
  await assertFails(agent2Shop.collection("installment_schedules").doc("sched_1").get());
  await assertFails(agent1Shop.collection("installment_schedules").doc("sched_1").delete());

  // Expense record
  await assertSucceeds(
    agent1Shop.collection("expenses").doc("exp_1").set({
      userId: AGENT1_UID,
      localId: 1,
      title: "Transport Kolwezi",
      amount: 15.0,
      currency: "USD",
      dayKey: "2026-11-29",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Chat message
  await assertSucceeds(
    agent1Shop.collection("chat_messages").doc("msg_1").set({
      senderId: AGENT1_UID,
      senderRole: "AGENT",
      senderName: "Agent Kolwezi",
      text: "Client prêt pour livraison solaire.",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Client cannot write cash_drops, cash_drop_secrets, or user role claims
  await assertFails(
    ownerShop.collection("cash_drops").doc("drop_1").set({ userId: OWNER_UID, amount: 100 })
  );
  await assertFails(ownerShop.collection("cash_drop_secrets").doc("drop_1").get());
  await assertFails(
    agent1Shop.collection("users").doc(AGENT1_UID).set({ role: "owner", shopId: SHOP_ID })
  );
});
