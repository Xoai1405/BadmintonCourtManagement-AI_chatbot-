// Chuyển mọi request /api/* từ Cloudflare Pages sang backend trên Azure.
export async function onRequest({ request, env }) {
  // Địa chỉ backend lấy từ biến môi trường của Cloudflare, bỏ "/" thừa ở cuối
  const backend = (env.BACKEND_URL || "").replace(/\/+$/, "");
  if (!backend) {
    return new Response("Chưa cấu hình BACKEND_URL", { status: 500 });
  }

  // Giữ nguyên đường dẫn và query: /api/v1/courts?x=1 -> https://backend/api/v1/courts?x=1
  const url = new URL(request.url);
  const target = backend + url.pathname + url.search;

  // Tạo request mới tới backend, copy nguyên method, header (Authorization, Cookie, Origin) và body
  const proxied = new Request(target, request);

  // Trả nguyên response của backend (kể cả Set-Cookie) về cho trình duyệt
  return fetch(proxied, { redirect: "manual" });
}