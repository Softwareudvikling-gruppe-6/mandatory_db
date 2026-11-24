const { test, expect } = require("@playwright/test");

test("swagger ui loads", async ({ page }) => {
  await page.goto("/");
  await expect(page).toHaveTitle(/Swagger UI/);
});
