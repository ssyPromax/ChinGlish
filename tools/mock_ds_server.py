#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Local mock of the DeepSeek streaming endpoint, for emulator testing only.

Listens on 0.0.0.0:8765 and serves POST /chat/completions as SSE.
Run from the host while the emulator is up; the test APK points at
http://10.0.2.2:8765/chat/completions.
"""
import json
import sys
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

CHUNKS = [
    ("reasoning", "先核对音标和词形，再按词性给例句。"),
    ("content", "control\t/kənˈtrəʊl/\tcontrolled，controlling\n\n"),
    ("content", "v. 控制、管理、操纵\n\n"),
    ("content", "She controls the company's budget\n她掌管公司预算\n\n"),
    ("content", "Police struggled to control the crowd\n警方努力控制人群\n\n"),
    ("content", "n. 控制（力）、管理、控制装置（可数/不可数视义）\n\n"),
    ("content", "He lost control of the car\n他失去了对车的控制\n\n"),
    ("content", "The controls are on the left\n控制装置在左边\n\n"),
    ("content", "under control 在控制之下\nThe situation is under control\n局势已得到控制\n\n"),
    ("content", "out of control 失控\nThe car went out of control\n汽车失控了\n\n"),
    ("content", "易错点\n1. 拼写：controlled / controlling 双写 l。\n2. in control of（主动掌控）与 in the control of（被……控制）意思相反。\n"),
]


class Handler(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def do_POST(self):
        length = int(self.headers.get("Content-Length", "0"))
        body = self.rfile.read(length)
        print("REQ", self.path, "body:", body.decode("utf-8", "replace")[:800], flush=True)

        self.send_response(200)
        self.send_header("Content-Type", "text/event-stream; charset=utf-8")
        self.send_header("Cache-Control", "no-cache")
        self.send_header("Connection", "close")
        self.end_headers()
        try:
            for kind, text in CHUNKS:
                delta = {"reasoning_content": text} if kind == "reasoning" else {"content": text}
                event = {"id": "mock", "choices": [{"index": 0, "delta": delta}]}
                self.wfile.write(("data: " + json.dumps(event, ensure_ascii=False) + "\n\n").encode("utf-8"))
                self.wfile.flush()
                time.sleep(0.35)
            self.wfile.write(b"data: [DONE]\n\n")
            self.wfile.flush()
        except BrokenPipeError:
            print("client disconnected", flush=True)
        print("DONE", flush=True)

    def log_message(self, fmt, *args):
        pass


def main():
    port = int(sys.argv[1]) if len(sys.argv) > 1 else 8765
    server = ThreadingHTTPServer(("0.0.0.0", port), Handler)
    print("mock DeepSeek listening on 0.0.0.0:%d" % port, flush=True)
    server.serve_forever()


if __name__ == "__main__":
    main()
