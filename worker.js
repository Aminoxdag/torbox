// Stateless TorBox API proxy for https://aminoxdag.github.io/torbox/
// The API key is forwarded per request and is never stored or logged here.
const ALLOWED_ORIGIN = "https://aminoxdag.github.io";
const ALLOWED_PATHS = new Set([
  "/v1/api/user/me",
  "/v1/api/torrents/mylist",
  "/v1/api/webdl/mylist",
  "/v1/api/torrents/requestdl",
  "/v1/api/webdl/requestdl",
  "/v1/api/torrents/createtorrent",
  "/v1/api/webdl/createwebdownload",
  "/v1/api/torrents/edittorrent",
  "/v1/api/webdl/editwebdownload"
]);
const ALLOWED_METHODS = new Set(["GET", "POST", "PUT"]);

function corsHeaders(request) {
  const origin = request.headers.get("Origin");
  if (origin !== ALLOWED_ORIGIN) return {};
  return {
    "Access-Control-Allow-Origin": ALLOWED_ORIGIN,
    "Access-Control-Allow-Methods": "GET, POST, PUT, OPTIONS",
    "Access-Control-Allow-Headers": "Authorization, Content-Type, Accept",
    "Access-Control-Max-Age": "86400",
    "Vary": "Origin"
  };
}

function json(request, status, body) {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      ...corsHeaders(request),
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store"
    }
  });
}

export default {
  async fetch(request) {
    const url = new URL(request.url);
    const origin = request.headers.get("Origin");

    if (origin !== ALLOWED_ORIGIN) {
      return json(request, 403, { success: false, error: "FORBIDDEN_ORIGIN", detail: "Origin not allowed" });
    }
    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: corsHeaders(request) });
    }
    if (!ALLOWED_METHODS.has(request.method) || !ALLOWED_PATHS.has(url.pathname)) {
      return json(request, 404, { success: false, error: "NOT_ALLOWED", detail: "Endpoint not allowed" });
    }

    const authorization = request.headers.get("Authorization");
    const hasToken = url.searchParams.has("token");
    if (!authorization && !hasToken) {
      return json(request, 401, { success: false, error: "NO_AUTH", detail: "Missing TorBox API key" });
    }

    const target = new URL(`https://api.torbox.app${url.pathname}${url.search}`);
    const headers = new Headers();
    if (authorization) headers.set("Authorization", authorization);
    const contentType = request.headers.get("Content-Type");
    if (contentType) headers.set("Content-Type", contentType);
    headers.set("Accept", "application/json");

    let upstream;
    try {
      upstream = await fetch(target, {
        method: request.method,
        headers,
        body: request.method === "GET" ? undefined : request.body,
        redirect: "manual"
      });
    } catch {
      return json(request, 502, { success: false, error: "UPSTREAM_UNREACHABLE", detail: "Could not reach TorBox API" });
    }

    const responseHeaders = new Headers(corsHeaders(request));
    responseHeaders.set("Cache-Control", "no-store");
    const upstreamType = upstream.headers.get("Content-Type");
    if (upstreamType) responseHeaders.set("Content-Type", upstreamType);
    return new Response(upstream.body, { status: upstream.status, headers: responseHeaders });
  }
};
