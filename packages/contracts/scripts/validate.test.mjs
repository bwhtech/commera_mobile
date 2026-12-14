import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import test from "node:test";

const root = resolve(import.meta.dirname, "..");

function readJSON(relativePath) {
  return JSON.parse(readFileSync(resolve(root, relativePath), "utf8"));
}

test("Commera v2 success fixtures use { data } envelope", () => {
  const successFixtures = [
    "fixtures/home.get_home.json",
    "fixtures/orders.get_orders.json",
    "fixtures/catalog.get_pricing_rows.json",
    "fixtures/inventory.get_inventory.json",
    "fixtures/mobile.get_metrics.json",
    "fixtures/mobile.register_device_token.json",
  ];

  for (const fixturePath of successFixtures) {
    const payload = readJSON(fixturePath);
    assert.deepEqual(Object.keys(payload), ["data"], `${fixturePath} must only contain "data"`);
  }
});

test("Commera v2 error fixture uses { errors: [{ type, message }] } envelope", () => {
  const payload = readJSON("fixtures/error.envelope.json");
  assert.deepEqual(Object.keys(payload), ["errors"]);
  assert.ok(Array.isArray(payload.errors) && payload.errors.length > 0);
  for (const item of payload.errors) {
    assert.equal(typeof item.type, "string");
    assert.equal(typeof item.message, "string");
  }
});

test("Orders fixture uses documented payment states and fulfilment stages", () => {
  const paymentStates = new Set([
    "paid",
    "cod",
    "pending",
    "partially_paid",
    "not_charged",
    "refunded",
    "partially_refunded",
  ]);
  const fulfilmentStages = new Set([
    "to_fulfil",
    "awaiting_payment",
    "processing",
    "shipped",
    "delivered",
    "closed",
    "cancelled",
    "returned",
  ]);

  const { data: orders } = readJSON("fixtures/orders.get_orders.json");
  assert.ok(orders.length > 0);
  for (const order of orders) {
    assert.ok(paymentStates.has(order.payment_state), `Unexpected payment_state: ${order.payment_state}`);
    assert.ok(fulfilmentStages.has(order.fulfilment_stage), `Unexpected fulfilment_stage: ${order.fulfilment_stage}`);
  }
});

test("OAuth 2 token fixture matches Frappe get_token response shape", () => {
  const token = readJSON("fixtures/oauth2.get_token.json");
  assert.equal(typeof token.access_token, "string");
  assert.equal(token.token_type, "Bearer");
  assert.equal(typeof token.expires_in, "number");
  assert.ok(token.expires_in > 0);
});

test("Phase 1 metrics fixture defines all four core metrics and attention counts", () => {
  const { data } = readJSON("fixtures/mobile.get_metrics.json");
  const kinds = data.metrics.map((metric) => metric.kind);
  assert.deepEqual(kinds, ["total_sales", "orders", "sessions", "conversion"]);
  for (const metric of data.metrics) {
    assert.equal(metric.series.length, metric.prior_series.length);
    assert.ok(metric.series.length >= 4);
  }
  assert.equal(typeof data.attention.orders_to_ship, "number");
  assert.equal(typeof data.attention.unpaid_orders, "number");
  assert.equal(typeof data.attention.low_stock, "number");
});

test("Phase 1 push registration fixture defines platform and notification toggles", () => {
  const { data } = readJSON("fixtures/mobile.register_device_token.json");
  assert.ok(["ios", "android"].includes(data.platform));
  assert.equal(typeof data.preferences.new_orders, "boolean");
  assert.equal(typeof data.preferences.low_stock, "boolean");
  assert.equal(typeof data.preferences.payouts, "boolean");
});

test("Phase 1 WebView bridge fixture defines title, toast, back, and scanner messages", () => {
  const { messages } = readJSON("fixtures/mobile.webview_bridge.json");
  const types = messages.map((message) => message.type);
  assert.deepEqual(types, ["title", "toast", "back", "scanner"]);
});

test("Design tokens define all four prototype directions in light and dark modes", () => {
  const tokens = readJSON("tokens/design-tokens.json");
  const requiredDirections = ["original", "studio", "pulse", "dispatch"];
  const requiredKeys = [
    "paper",
    "surface",
    "light",
    "ink",
    "sub",
    "line",
    "brand",
    "hot",
    "tint",
    "good",
    "mint",
    "warn",
    "yellow",
    "bad",
    "rose",
    "cool",
    "ice",
  ];
  const hexColor = /^#[0-9a-fA-F]{6}$/;

  for (const direction of requiredDirections) {
    const theme = tokens.directions[direction];
    assert.ok(theme, `Missing direction: ${direction}`);
    for (const mode of ["light", "dark"]) {
      for (const key of requiredKeys) {
        assert.match(theme[mode][key], hexColor, `${direction}.${mode}.${key} must be a 6-digit hex color`);
      }
    }
  }
});
