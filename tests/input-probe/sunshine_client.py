#!/usr/bin/env python3
# 本机 Sunshine 控制面客户端：只做 /applist、/launch、/cancel。
# 临时验证用，不作为产品运行时代码。

import argparse
import http.client
import re
import secrets
import ssl
import sys


def request(args, path):
    ctx = ssl.create_default_context()
    ctx.check_hostname = False
    ctx.verify_mode = ssl.CERT_NONE
    ctx.load_cert_chain(args.cert, args.key)
    conn = http.client.HTTPSConnection(args.host, args.port, context=ctx,
                                       timeout=args.timeout)
    conn.request("GET", path)
    resp = conn.getresponse()
    body = resp.read().decode("utf-8", "replace")
    status = resp.status
    conn.close()
    return status, body


def main():
    parser = argparse.ArgumentParser(description="Sunshine 控制面验证客户端")
    parser.add_argument("--host", default="127.0.0.1")
    parser.add_argument("--port", type=int, default=47984)
    parser.add_argument("--cert", required=True)
    parser.add_argument("--key", required=True)
    parser.add_argument("--uniqueid", default="mq-packet-test")
    parser.add_argument("--timeout", type=float, default=20)
    sub = parser.add_subparsers(dest="cmd", required=True)
    sub.add_parser("applist")
    launch = sub.add_parser("launch")
    launch.add_argument("--appid", required=True)
    launch.add_argument("--width", type=int, default=1920)
    launch.add_argument("--height", type=int, default=1080)
    launch.add_argument("--fps", type=int, default=60)
    sub.add_parser("cancel")
    args = parser.parse_args()

    try:
        if args.cmd == "applist":
            status, body = request(args, f"/applist?uniqueid={args.uniqueid}")
            print(f"status {status}")
            print(body)
        elif args.cmd == "cancel":
            status, body = request(args, f"/cancel?uniqueid={args.uniqueid}")
            print(f"status {status}")
            print(body)
        else:
            rikey = secrets.token_hex(16)
            rikeyid = secrets.randbelow(2**31 - 1)
            path = (
                f"/launch?uniqueid={args.uniqueid}&appid={args.appid}"
                f"&mode={args.width}x{args.height}x{args.fps}"
                "&additionalStates=1&sops=0"
                f"&rikey={rikey}&rikeyid={rikeyid}"
                "&localAudioPlayMode=0&surroundAudioInfo=0"
                "&remoteControllersBitmap=0&gcmap=0&gcpersist=0"
            )
            status, body = request(args, path)
            print(f"status {status}")
            print(body)
            match = re.search(r"<sessionUrl0>(.*?)</sessionUrl0>", body)
            if match is None:
                print("error: sessionUrl0 not found", file=sys.stderr)
                return 2
            print(f"RIKEY={rikey}")
            print(f"RIKEYID={rikeyid}")
            print(f"SESSION={match.group(1)}")
    except (OSError, ssl.SSLError, http.client.HTTPException) as exc:
        print(f"error: {exc}", file=sys.stderr)
        return 2
    return 0


if __name__ == "__main__":
    sys.exit(main())
