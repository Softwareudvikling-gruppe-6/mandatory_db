const { defineConfig } = require("@playwright/test");

module.exports = defineConfig({
  testDir: ".",
  use: {
    baseURL: "http://127.0.0.1:8081",
    launchOptions: { args: ["--no-sandbox", "--disable-dev-shm-usage"] },
  },
});
