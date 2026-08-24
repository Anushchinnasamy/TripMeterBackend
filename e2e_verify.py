#!/usr/bin/env python3
"""Comprehensive E2E live verification - real HTTP calls against a running
instance backed by real Postgres/Redis. Documents/R2 deliberately skipped
(no R2 credentials provisioned). Prints PASS/FAIL per check and a summary.
"""
import json
import os
import random
import sys
import time
import urllib.error
import urllib.request
import uuid
from datetime import datetime, timedelta, timezone

BASE_URL = os.environ.get("TRIPMETER_BASE_URL", sys.argv[1] if len(sys.argv) > 1 else "http://localhost:8080")
JOB_RUNNER_TOKEN = os.environ.get("TRIPMETER_JOB_RUNNER_TOKEN", "dev-job-runner-token")
random.seed()  # fresh emails each run - a live deploy accumulates data across runs, unlike the disposable local DB

results = []  # (name, ok, detail)


def check(name, cond, detail=""):
    results.append((name, bool(cond), detail))
    mark = "PASS" if cond else "FAIL"
    print(f"[{mark}] {name}" + (f" - {detail}" if (detail and not cond) else ""))


def request(method, path, token=None, body=None, expect_status=None, extra_headers=None):
    url = BASE_URL + path
    data = json.dumps(body).encode("utf-8") if body is not None else None
    req = urllib.request.Request(url, data=data, method=method)
    if body is not None:
        req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", f"Bearer {token}")
    if extra_headers:
        for k, v in extra_headers.items():
            req.add_header(k, v)
    try:
        with urllib.request.urlopen(req) as resp:
            raw = resp.read()
            if not raw:
                return resp.status, None, dict(resp.headers)
            try:
                return resp.status, json.loads(raw), dict(resp.headers)
            except json.JSONDecodeError:
                return resp.status, raw.decode("utf-8", "replace"), dict(resp.headers)
    except urllib.error.HTTPError as e:
        raw = e.read()
        try:
            return e.code, json.loads(raw), dict(e.headers)
        except json.JSONDecodeError:
            return e.code, raw.decode("utf-8", "replace"), dict(e.headers)


def register(email, password, display_name):
    status, body, _ = request("POST", "/api/v1/auth/register",
                               body={"email": email, "password": password, "displayName": display_name})
    return status, body


riders = []  # list of dicts: token, riderId, email, password, vehicleId, isEv


def setup_riders():
    print("\n=== Setup: registering riders, profiles, vehicles ===")
    run_id = uuid.uuid4().hex[:8]  # unique per run - a live deploy keeps data across runs, unlike the disposable local DB
    specs = [
        (f"e2e1-{run_id}@example.com", "Chennai", "Tamil Nadu", "PETROL"),
        (f"e2e2-{run_id}@example.com", "Chennai", "Tamil Nadu", "PETROL"),
        (f"e2e3-{run_id}@example.com", "Chennai", "Tamil Nadu", "PETROL"),
        (f"e2e4-{run_id}@example.com", "Chennai", "Tamil Nadu", "PETROL"),
        (f"e2e5-{run_id}@example.com", "Chennai", "Tamil Nadu", "PETROL"),
        (f"e2e6-{run_id}@example.com", "Bangalore", "Karnataka", "EV"),
        (f"e2e7-{run_id}@example.com", "Chennai", "Tamil Nadu", "PETROL"),  # throwaway, for deletion test
    ]
    for email, city, state, vtype in specs:
        pwd = "correct-horse-battery-e2e"
        status, body = register(email, pwd, "E2E " + email.split("@")[0])
        check(f"register {email}", status == 201, f"status={status} body={body}")
        token = body["accessToken"]

        status, prof, _ = request("PUT", "/api/v1/me", token=token,
                                   body={"city": city, "state": state, "preferredLanguage": "en",
                                         "recoveryPhone": "9" + str(random.randint(100000000, 999999999))})
        check(f"update profile {email}", status == 200, f"status={status} body={prof}")

        vbody = {
            "nickname": "E2E Vehicle", "make": "Honda" if vtype == "PETROL" else "Ather",
            "model": "Activa 6G" if vtype == "PETROL" else "450X",
            "type": vtype, "registrationNo": "TN" + str(random.randint(10, 99)) + "AB" + str(random.randint(1000, 9999)),
            "purchasePrice": 85000, "currentOdometer": 5000, "serviceIntervalKm": 3000,
        }
        if vtype == "PETROL":
            vbody["tankCapacityL"] = 5.3
        else:
            vbody["batteryKwh"] = 3.7
        status, veh, _ = request("POST", "/api/v1/vehicles", token=token, body=vbody)
        check(f"create vehicle {email}", status == 201, f"status={status} body={veh}")

        riders.append({
            "email": email, "password": pwd, "token": token,
            "riderId": prof.get("riderId") if prof else None,
            "vehicleId": veh["id"] if status == 201 else None,
            "isEv": vtype == "EV", "city": city,
        })


def get_platform_id(token):
    status, platforms, _ = request("GET", "/api/v1/platforms", token=token)
    check("list platforms", status == 200 and len(platforms) > 0, f"status={status}")
    return platforms[0]["id"], platforms[0]["code"]


def log_shifts_and_energy(rider, platform_id, days=18):
    token = rider["token"]
    vehicle_id = rider["vehicleId"]
    is_ev = rider["isEv"]
    odometer = 5000.0
    today = datetime.now(timezone.utc).replace(hour=0, minute=0, second=0, microsecond=0)
    shifts_ok = 0
    energy_ok = 0
    km_since_energy = 0.0

    for d in range(days):
        day = today - timedelta(days=days - d)
        if random.random() < 0.8:
            start = day.replace(hour=random.choice([11, 18]), minute=0)
            end = start + timedelta(hours=random.uniform(3, 5))
            distance = round(random.uniform(30, 70), 1)
            orders = random.randint(6, 14)
            gross = round(orders * random.uniform(40, 60), 2)
            new_odo = round(odometer + distance, 1)
            status, resp, _ = request("POST", "/api/v1/shifts", token=token, body={
                "vehicleId": vehicle_id, "platformId": platform_id,
                "startedAt": start.isoformat(), "endedAt": end.isoformat(),
                "grossEarnings": gross, "tips": round(orders * 2, 2), "ordersCount": orders,
                "startOdometer": odometer, "endOdometer": new_odo, "clientUuid": str(uuid.uuid4()),
            })
            if status == 201:
                shifts_ok += 1
                km_since_energy += new_odo - odometer
                odometer = new_odo
            else:
                print(f"  shift create failed: {status} {resp}")

        if is_ev and km_since_energy >= 35:
            status, resp, _ = request("POST", "/api/v1/charge-entries", token=token, body={
                "vehicleId": vehicle_id, "chargedAt": day.replace(hour=22).isoformat(), "odometer": odometer,
                "unitsKwh": 2.8, "tariffPerUnit": 8.0, "socBeforePct": 25, "socAfterPct": 95,
                "source": "HOME", "clientUuid": str(uuid.uuid4()),
            })
            if status == 201:
                energy_ok += 1
            km_since_energy = 0.0
        elif not is_ev and km_since_energy >= 100:
            litres = round(km_since_energy / 45, 2)
            status, resp, _ = request("POST", "/api/v1/fuel-entries", token=token, body={
                "vehicleId": vehicle_id, "filledAt": day.replace(hour=20).isoformat(), "odometer": odometer,
                "litres": litres, "pricePerLitre": 105.0, "totalAmount": round(litres * 105.0, 2),
                "isTankFull": True, "clientUuid": str(uuid.uuid4()),
            })
            if status == 201:
                energy_ok += 1
            km_since_energy = 0.0

    return shifts_ok, energy_ok, odometer


def main():
    print(f"Target: {BASE_URL}")
    setup_riders()

    print("\n=== Logging shifts + fuel/charge entries ===")
    platform_id, platform_code = get_platform_id(riders[0]["token"])
    for rider in riders[:6]:  # skip the throwaway 7th for now
        shifts_ok, energy_ok, final_odo = log_shifts_and_energy(rider, platform_id, days=18)
        check(f"shifts logged for {rider['email']}", shifts_ok >= 5, f"only {shifts_ok}")
        rider["finalOdometer"] = final_odo
        print(f"  {rider['email']}: {shifts_ok} shifts, {energy_ok} energy entries")

    print("\n=== Expenses ===")
    r = riders[0]
    status, exp, _ = request("POST", "/api/v1/expenses", token=r["token"], body={
        "vehicleId": r["vehicleId"], "category": "MAINTENANCE", "amount": 450.0,
        "incurredAt": datetime.now(timezone.utc).isoformat(), "clientUuid": str(uuid.uuid4()),
    })
    check("create expense", status == 201, f"status={status} body={exp}")

    status, rec, _ = request("POST", "/api/v1/recurring-expenses", token=r["token"], body={
        "vehicleId": r["vehicleId"], "category": "INSURANCE", "amount": 500.0,
        "period": "MONTHLY", "startDate": (datetime.now(timezone.utc) - timedelta(days=60)).date().isoformat(),
        "clientUuid": str(uuid.uuid4()),
    })
    check("create recurring expense", status == 201, f"status={status} body={rec}")

    status, fca, _ = request("GET", f"/api/v1/expenses/fixed-cost-allocation?yearMonth={datetime.now().strftime('%Y-%m')}", token=r["token"])
    check("fixed cost allocation", status == 200, f"status={status} body={fca}")

    print("\n=== Earnings ===")
    status, dash, _ = request("GET", "/api/v1/earnings/dashboard", token=r["token"])
    check("earnings dashboard", status == 200 and "monthToDate" in dash, f"status={status} body={dash}")
    print(f"  monthToDate net: {dash.get('monthToDate', {}).get('net') if status == 200 else 'n/a'}")

    today_str = datetime.now(timezone.utc).date().isoformat()
    status, daily, _ = request("GET", f"/api/v1/earnings/daily?date={today_str}", token=r["token"])
    check("earnings daily", status == 200, f"status={status} body={daily}")

    from_str = (datetime.now(timezone.utc) - timedelta(days=14)).date().isoformat()
    status, rollup, _ = request("GET", f"/api/v1/earnings/range?from={from_str}&to={today_str}", token=r["token"])
    check("earnings range", status == 200 and rollup.get("net") is not None, f"status={status} body={rollup}")

    print("\n=== Mileage ===")
    status, mileage, _ = request("GET", f"/api/v1/vehicles/{r['vehicleId']}/mileage", token=r["token"])
    check("mileage computed (petrol)", status == 200 and mileage.get("rollingValue") is not None,
          f"status={status} body={mileage}")
    print(f"  rollingValue: {mileage.get('rollingValue') if status == 200 else 'n/a'}")

    ev_rider = riders[5]
    status, ev_mileage, _ = request("GET", f"/api/v1/vehicles/{ev_rider['vehicleId']}/mileage", token=ev_rider["token"])
    check("efficiency computed (EV)", status == 200 and ev_mileage.get("rollingValue") is not None,
          f"status={status} body={ev_mileage}")

    print("\n=== Maintenance rate ===")
    status, maint, _ = request("GET", f"/api/v1/vehicles/{r['vehicleId']}/maintenance-rate", token=r["token"])
    check("maintenance rate", status == 200, f"status={status} body={maint}")

    print("\n=== Monthly ledger / growth ===")
    ym = datetime.now().strftime("%Y-%m")
    status, derived, _ = request("GET", f"/api/v1/monthly/derived?yearMonth={ym}", token=r["token"])
    check("monthly derived", status == 200, f"status={status} body={derived}")

    status, growth, _ = request("GET", f"/api/v1/monthly/growth?yearMonth={ym}", token=r["token"])
    check("monthly growth", status == 200, f"status={status} body={growth}")
    print(f"  growth reason: {growth.get('reason') if status == 200 else 'n/a'} (NO_BASELINE expected, first month)")

    print("\n=== EV projection (from a petrol vehicle) ===")
    status, projection, _ = request("POST", f"/api/v1/vehicles/{r['vehicleId']}/ev-projection", token=r["token"], body={
        "evPrice": 145000, "evEfficiencyKmPerKwh": 50, "electricityTariffPerUnit": 8.0,
        "evMaintenanceRatePerKm": 0.25,
    })
    check("ev projection", status == 200, f"status={status} body={projection}")
    print(f"  breakevenMonths: {projection.get('breakevenMonths') if status == 200 else 'n/a'}, reason={projection.get('reason') if status == 200 else 'n/a'}")

    print("\n=== Benchmarks (5-rider cohort in Chennai) ===")
    status, bench, _ = request("GET", f"/api/v1/benchmarks/city?platformId={platform_id}", token=r["token"])
    check("benchmark endpoint responds", status == 200, f"status={status} body={bench}")
    print(f"  riderCount={bench.get('riderCount') if status == 200 else 'n/a'}, reason={bench.get('reason') if status == 200 else 'n/a'}")
    check("benchmark cohort met (5 Chennai riders)", status == 200 and bench.get("reason") is None and bench.get("riderCount", 0) >= 5,
          f"body={bench}")

    print("\n=== Fuel price (no vendor configured) ===")
    status, fp, _ = request("GET", "/api/v1/fuel-price/suggested", token=r["token"])
    check("fuel price responds", status == 200, f"status={status} body={fp}")
    check("fuel price reason is NOT_CONFIGURED or INSUFFICIENT_DATA", status == 200 and fp.get("reason") in ("NOT_CONFIGURED", "INSUFFICIENT_DATA"),
          f"body={fp}")

    print("\n=== Offline sync batch ===")
    op_id = str(uuid.uuid4())
    status, sync_resp, _ = request("POST", "/api/v1/sync/batch", token=r["token"], body={
        "operations": [{
            "clientOperationId": op_id, "type": "EXPENSE_CREATE",
            "payload": {"vehicleId": r["vehicleId"], "category": "PARKING", "amount": 50.0,
                        "incurredAt": datetime.now(timezone.utc).isoformat(), "clientUuid": str(uuid.uuid4())},
        }],
    })
    check("sync batch applies", status == 200 and sync_resp["results"][0]["status"] == "APPLIED",
          f"status={status} body={sync_resp}")

    print("\n=== Jobs ===")
    status, job_resp, _ = request("POST", "/api/v1/jobs/run", extra_headers={"X-Job-Token": JOB_RUNNER_TOKEN})
    check("jobs run", status == 200, f"status={status} body={job_resp}")
    print(f"  {job_resp if status == 200 else ''}")

    print("\n=== Data export ===")
    status, export, _ = request("GET", "/api/v1/me/export", token=r["token"])
    sections = export.get("sections", {}) if status == 200 else {}
    check("data export", status == 200 and len(sections.get("shifts", [])) > 0,
          f"status={status} sections={list(sections.keys()) if status == 200 else export}")

    print("\n=== OTP request (rate limit + shape, no real SMS) ===")
    status, otp_resp, _ = request("POST", "/api/v1/me/phone/request-otp", token=r["token"])
    check("otp request accepted", status == 202, f"status={status} body={otp_resp}")

    print("\n=== Step-up + account deletion (throwaway rider) ===")
    throwaway = riders[6]
    status, del_resp, _ = request("DELETE", "/api/v1/me", token=throwaway["token"])
    check("deletion without step-up rejected", status == 403, f"status={status} body={del_resp}")

    status, verify_resp, _ = request("POST", "/api/v1/auth/verify-password", token=throwaway["token"],
                                      body={"password": throwaway["password"]})
    check("step-up verify", status == 200, f"status={status} body={verify_resp}")

    status, del_resp2, _ = request("DELETE", "/api/v1/me", token=throwaway["token"])
    check("deletion after step-up succeeds", status == 204, f"status={status} body={del_resp2}")

    status, login_after_delete, _ = request("POST", "/api/v1/auth/login", body={
        "email": throwaway["email"], "password": throwaway["password"]})
    check("login blocked after deletion", status == 401, f"status={status}")

    print("\n=== Rate limiting (global per-rider) ===")
    hit_429 = False
    for _ in range(105):
        status, _, _ = request("GET", "/api/v1/vehicles", token=r["token"])
        if status == 429:
            hit_429 = True
            break
    check("rate limit trips past 100/min", hit_429)

    print("\n=== Metrics + OpenAPI ===")
    status, metrics, headers = request("GET", "/actuator/prometheus", token=r["token"])
    metrics_text = metrics if isinstance(metrics, str) else ""
    check("prometheus metrics present", status == 200 and "tripmeter_sync_batch_size" in metrics_text, f"status={status}")

    status, _, _ = request("GET", "/v3/api-docs")
    check("openapi docs reachable", status == 200)

    print("\n\n=== SUMMARY ===")
    passed = sum(1 for _, ok, _ in results if ok)
    total = len(results)
    print(f"{passed}/{total} checks passed")
    if passed != total:
        print("\nFAILURES:")
        for name, ok, detail in results:
            if not ok:
                print(f"  - {name}: {detail}")
    return 0 if passed == total else 1


if __name__ == "__main__":
    sys.exit(main())
