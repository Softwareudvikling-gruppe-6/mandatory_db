window.onload = function () {
  const apiOrigin = window.location.protocol + "//" + window.location.hostname + ":8080";
  const prefixes = ["/mysql", "/mongodb", "/neo4j"];

  function prefixFor(url) {
    try {
      const parsed = new URL(url);
      if (parsed.origin !== apiOrigin) {
        return undefined;
      }
      return prefixes.find(function (prefix) {
        return parsed.pathname === prefix || parsed.pathname.startsWith(prefix + "/");
      });
    } catch (error) {
      return undefined;
    }
  }

  window.ui = SwaggerUIBundle({
    urls: [
      { url: apiOrigin + "/mysql/v3/api-docs", name: "MySQL" },
      { url: apiOrigin + "/mongodb/v3/api-docs", name: "MongoDB" },
      { url: apiOrigin + "/neo4j/v3/api-docs", name: "Neo4j" }
    ],
    "urls.primaryName": "MySQL",
    dom_id: "#swagger-ui",
    deepLinking: true,
    presets: [SwaggerUIBundle.presets.apis, SwaggerUIStandalonePreset],
    layout: "StandaloneLayout",
    requestInterceptor: async function (request) {
      const prefix = prefixFor(request.url);
      if (!prefix) {
        return request;
      }

      request.credentials = "include";
      const method = request.method?.toUpperCase();
      if (method === "GET" || method === "HEAD") {
        return request;
      }

      const response = await fetch(apiOrigin + prefix + "/api/auth/csrf", {
        credentials: "include",
        cache: "no-store"
      });

      if (!response.ok) {
        throw new Error("Kunne ikke hente CSRF-token: HTTP " + response.status);
      }

      const { headerName, token } = await response.json();
      request.headers ??= {};
      request.headers[headerName] = token;
      return request;
    }
  });
};
