#!/usr/bin/env python3
"""接口冒烟测试：验证「发布 -> 匹配 -> 申请 -> 审核 -> 完成」主链路。

用法：
    python scripts/smoke_test.py [base_url]
"""

import json
import sys
import urllib.error
import urllib.request

BASE = sys.argv[1] if len(sys.argv) > 1 else "http://localhost:8080"
PASSED, FAILED = [], []


def request(method, path, body=None, token=None):
    data = json.dumps(body).encode() if body is not None else None
    req = urllib.request.Request(BASE + path, data=data, method=method)
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("X-Token", token)
    try:
        with urllib.request.urlopen(req, timeout=15) as resp:
            payload = json.loads(resp.read().decode())
    except urllib.error.HTTPError as e:
        payload = json.loads(e.read().decode() or "{}")
    if payload.get("code") != 0:
        raise AssertionError(f"{path} 返回错误: {payload}")
    return payload["data"]


def check(name, condition, detail=""):
    if condition:
        PASSED.append(name)
        print(f"  [PASS] {name}")
    else:
        FAILED.append(name)
        print(f"  [FAIL] {name} {detail}")


def login(username, password):
    return request("POST", "/api/auth/login", {"username": username, "password": password})


print("=" * 62)
print("校园失物招领 · 接口冒烟测试")
print("=" * 62)

print("\n[1] 登录")
zhangsan = login("zhangsan", "123456")
lisi = login("lisi", "123456")
check("zhangsan 登录成功", bool(zhangsan["token"]))
check("lisi 登录成功", bool(lisi["token"]))

print("\n[2] 发布失物，验证自动匹配")
lost = request("POST", "/api/items", {
    "type": "LOST",
    "title": "丢失黑色蓝牙耳机（冒烟测试）",
    "description": "黑色无线蓝牙耳机，充电盒背面有划痕",
    "category": "ELECTRONICS",
    "color": "黑色",
    "location": "图书馆三楼自习室",
}, zhangsan["token"])
check("发布成功", lost["item"]["status"] in ("PUBLISHED", "MATCHED"))
print(f"       编号 {lost['item']['itemNo']} / 提示：{lost['tip']}")

print("\n[3] 发布招领，验证反向匹配命中")
found = request("POST", "/api/items", {
    "type": "FOUND",
    "title": "拾到黑色无线蓝牙耳机（冒烟测试）",
    "description": "图书馆三楼自习室捡到黑色蓝牙耳机，带充电盒，盒背有划痕",
    "category": "ELECTRONICS",
    "color": "黑色",
    "location": "图书馆三楼自习室",
}, lisi["token"])
matches = request("GET", f"/api/items/{found['item']['id']}/matches", token=lisi["token"])
check("招领发布后命中失物", len(matches) > 0)
if matches:
    top = matches[0]
    print(f"       最高分 {top['score']} | {top['reason']}")
    check("命中对象为刚发布的失物", top["lost"]["id"] == lost["item"]["id"])
    check("得分高于阈值", top["score"] >= 0.55)

print("\n[4] 提交认领申请")
order = request("POST", "/api/orders", {
    "itemId": lost["item"]["id"],
    "proof": "耳机柄上有蓝色贴纸，可提供购买记录",
}, lisi["token"])
check("订单创建为待审核", order["status"] == "PENDING")
check("单号格式正确", order["orderNo"].startswith("CO"))

print("\n[5] 重复申请应被拒绝")
try:
    request("POST", "/api/orders", {"itemId": lost["item"]["id"], "proof": "再申请"}, lisi["token"])
    check("重复申请被拦截", False, "未抛出异常")
except AssertionError as e:
    check("重复申请被拦截", "重复" in str(e), str(e))

print("\n[6] 发布者审核通过")
approved = request("PUT", f"/api/orders/{order['id']}/audit",
                   {"approve": True, "remark": "特征核对一致"}, zhangsan["token"])
check("订单变为审核通过", approved["status"] == "APPROVED")
item_after = request("GET", f"/api/items/{lost['item']['id']}", token=zhangsan["token"])
check("物品锁定为已认领", item_after["status"] == "CLAIMED")

print("\n[7] 确认归还，闭环")
completed = request("PUT", f"/api/orders/{order['id']}/complete", None, zhangsan["token"])
check("订单变为已完成", completed["status"] == "COMPLETED")
item_closed = request("GET", f"/api/items/{lost['item']['id']}", token=zhangsan["token"])
check("物品变为已完成", item_closed["status"] == "CLOSED")

print("\n[8] 非法流转应被状态机拦截")
try:
    request("PUT", f"/api/orders/{order['id']}/audit",
            {"approve": True, "remark": "重复审核"}, zhangsan["token"])
    check("终态不可再审核", False, "未抛出异常")
except AssertionError as e:
    check("终态不可再审核", "不支持" in str(e), str(e))

print("\n[9] 统计接口")
stats = request("GET", "/api/stats/overview")
check("统计包含已完成订单", stats["completedOrders"] >= 1)
print(f"       信息 {stats['totalItems']} 条 / 订单 {stats['totalOrders']} 单 / "
      f"完成率 {stats['claimSuccessRate']}%")

print("\n" + "=" * 62)
print(f"通过 {len(PASSED)} 项，失败 {len(FAILED)} 项")
print("=" * 62)
sys.exit(1 if FAILED else 0)
