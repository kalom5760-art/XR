#!/usr/bin/env python3
"""本地 mock OpenAI 兼容端点，仅用于验证 XR 的真实 HTTP 对话链路。"""
from http.server import BaseHTTPRequestHandler, HTTPServer
import json

class H(BaseHTTPRequestHandler):
    def do_POST(self):
        n = int(self.headers.get("Content-Length", 0))
        body = self.rfile.read(n)
        try:
            req = json.loads(body)
            user = ""
            for m in req.get("messages", []):
                if m.get("role") == "user":
                    user = m.get("content", "")
            reply = f"MOCK-OK: 收到你的消息「{user}」。这是一条来自本地 mock 的真实 HTTP 回复，证明 XR 的网络对话链路已打通。"
            data = {
                "choices": [{"message": {"role": "assistant", "content": reply}}]
            }
            out = json.dumps(data, ensure_ascii=False).encode("utf-8")
            self.send_response(200)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(out)))
            self.end_headers()
            self.wfile.write(out)
        except Exception as e:
            self.send_response(500); self.end_headers()
            self.wfile.write(str(e).encode())

    def log_message(self, *a):
        pass

if __name__ == "__main__":
    HTTPServer(("0.0.0.0", 8766), H).serve_forever()
