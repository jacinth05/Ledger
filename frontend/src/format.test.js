import { test } from "node:test";
import assert from "node:assert/strict";
import { range, shift, money } from "./format.js";
test("Leap year month", () => assert.equal(range("2024-02").to, "2024-02-29"));
test("Year boundary", () => assert.equal(shift("2026-12", 1), "2027-01"));
test("Indian grouping", () => assert.match(money(123456.78), /1,23,456.78/));
