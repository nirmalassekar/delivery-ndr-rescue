#!/usr/bin/env python3
"""Run from the project folder, with the app running: python3 run_eval.py 20"""
import datetime, random, collections, getpass, json, os, sys, urllib.request

BASE = "http://localhost:8080"
EXPECT = {"reattempt": "REATTEMPT_SCHEDULED", "address_update": "ADDRESS_UPDATED",
          "prepaid": "PREPAID_CONVERTED", "rto": "RTO_CONFIRMED"}

def call(path, body=None):
    req = urllib.request.Request(BASE + path,
        data=None if body is None else json.dumps(body).encode(),
        headers={"Content-Type": "application/json"})
    with urllib.request.urlopen(req, timeout=300) as r:
        return json.load(r)

limit = int(sys.argv[1]) if len(sys.argv) > 1 else 20
key = os.environ.get("TMS_API_KEY") or getpass.getpass("TMS key: ")
samples = [json.loads(l) for l in open("pilot-pack/sample_conversations.jsonl", encoding="utf-8")]
pool = list(call("/api/dashboard")["ndrEvents"])
random.shuffle(pool)
score, total, skipped, failures = collections.Counter(), collections.Counter(), 0, []

for s in samples[:limit]:
    action = s["gold"]["action"]
    if action == "no_reply":          # needs the reminder timer, test separately
        skipped += 1
        continue
    event = next((e for e in pool if e["reasonCode"] == s["reason_code"]
                  and (action != "prepaid" or e["paymentMode"] == "COD")), None)
    if not event:
        skipped += 1
        continue
    pool.remove(event)
    total[action] += 1
    try:
        cid = call("/api/eval/conversations", {"awb": event["awb"], "tms_api_key": key})["conversation_id"]
        replies = []
        for turn in s["customer_turns"]:
            replies += call(f"/api/eval/conversations/{cid}/messages", {"text": turn})["messages"]
        line = call("/api/dashboard/timeline/" + event["ndrId"])
        start = max(i for i, t in enumerate(line) if t["type"] == "CONTACTED")
        line = line[start:]
        outcomes = [t["detail"] for t in line if t["type"] == "OUTCOME"]
        if action == "reattempt" and (datetime.date.today() + datetime.timedelta(days=s["gold"]["day_offset"])).weekday() == 6:
            ok = not outcomes
        elif action in EXPECT:
            ok = outcomes == [EXPECT[action]]
        elif action == "opt_out":
            ok = any(t["type"] == "OPTED_OUT" for t in line)
        else:                          # only checks that nothing was written
            ok = not outcomes
        got = outcomes if ok else str(outcomes) + " " + str([r["text"] for r in replies])
    except Exception as ex:
        ok, got = False, type(ex).__name__ + " " + str(ex)[:80]
    score[action] += ok
    if not ok:
        failures.append(f"{s['conversation_id']} expected {action}, got {got}")
    print(s["conversation_id"], "PASS" if ok else "FAIL", flush=True)

print("\n--- RESULT ---")
for a in total:
    print(f"{a}: {score[a]}/{total[a]}")
print(f"TOTAL: {sum(score.values())}/{sum(total.values())}, skipped: {skipped}")
print("\n".join(failures[:15]))
