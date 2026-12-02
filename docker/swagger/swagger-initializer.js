window.onload = function () {
  const apiOrigin = window.location.protocol + "//" + window.location.hostname + ":8080";

  window.ui = SwaggerUIBundle({
    url: apiOrigin + "/v3/api-docs",
    dom_id: "#swagger-ui",
    deepLinking: true,
    presets: [SwaggerUIBundle.presets.apis, SwaggerUIStandalonePreset],
    layout: "StandaloneLayout",
    requestInterceptor: async function (request) {
      if (!request.url.startsWith(apiOrigin)) {
        return request;
      }

      request.credentials = "include";
      const method = request.method?.toUpperCase();
      if (method === "GET" || method === "HEAD") {
        return request;
      }

      const response = await fetch(apiOrigin + "/api/auth/csrf", {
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
