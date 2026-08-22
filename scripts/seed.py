#!/usr/bin/env python3
"""Seeds ~90 days of realistic data for three riders across two cities.

Run against a running dev instance (default http://localhost:8080):

    python3 scripts/seed.py
    python3 scripts/seed.py http://localhost:8080 14   # a smaller/faster run

Goes entirely through the real HTTP API - never touches Postgres directly -
so every derived figure (mileage, net earnings, daily/monthly summaries) is
computed by the same code path a real rider's data would go through. Uses
only the standard library so there's nothing to `pip install` first.

Riders: two in Chennai (one petrol two-wheeler, one EV two-wheeler - enough
for both mileage engines and a real 5-rider-minimum benchmark cohort once
combined with the third), one in Bangalore (petrol two-wheeler). Each gets
~65 days of shifts out of the last 90 (gig work has rest days), fuel/charge
entries every few days, and a handful of expenses.
"""

import json
import random
import sys
import time
import urllib.error
import urllib.request
import uuid
from datetime import datetime, timedelta, timezone

BASE_URL = sys.argv[1] if len(sys.argv) > 1 else "http://localhost:8080"
random.seed(42)  # reproducible runs

RIDERS = [
    {
        "email": "priya.seed@example.com",
        "password": "correct-horse-battery-1",
        "displayName": "Priya Seed",
        "city": "Chennai",
        "state": "Tamil Nadu",
        "vehicle_type": "PETROL",
        "vehicle": {
            "nickname": "Priya's Activa", "make": "Honda", "model": "Activa 6G",
            "registrationNo": "TN07AB1234", "tankCapacityL": 5.3,
        },
    },
    {
        "email": "arun.seed@example.com",
        "password": "correct-horse-battery-2",
        "displayName": "Arun Seed",
        "city": "Chennai",
        "state": "Tamil Nadu",
        "vehicle_type": "EV",
        "vehicle": {
            "nickname": "Arun's Ather", "make": "Ather", "model": "450X",
            "registrationNo": "TN09CD5678", "batteryKwh": 3.7,
        },
    },
    {
        "email": "deepak.seed@example.com",
        "password": "correct-horse-battery-3",
        "displayName": "Deepak Seed",
        "city": "Bangalore",
        "state": "Karnataka",
        "vehicle_type": "PETROL",
        "vehicle": {
            "nickname": "Deepak's Pulsar", "make": "Bajaj", "model": "Pulsar 150",
            "registrationNo": "KA05EF9012", "tankCapacityL": 15.0,
        },
    },
]

DAYS_OF_HISTORY = int(sys.argv[2]) if len(sys.argv) > 2 else 90
SHIFT_ODDS = 0.72  # a rest day roughly one day in 3-4


def request(method, path, token=None, body=None):
    # This script alone will comfortably exceed the API's own 100 req/min
    # per-rider rate limit (Phase 19) well before 90 days of shifts, energy
    # entries, and expenses are done for even one rider - a real, deliberate
    # limit, not something to raise just for seeding. So this retries a 429
    # honoring Retry-After, the same as any other well-behaved client should,
    # rather than requiring a manual config change before this script works.
    url = BASE_URL + path
    data = json.dumps(body).encode("utf-8") if body is not None else None
    for attempt in range(20):
        req = urllib.request.Request(url, data=data, method=method)
        req.add_header("Content-Type", "application/json")
        if token:
            req.add_header("Authorization", f"Bearer {token}")
        try:
            with urllib.request.urlopen(req) as resp:
                raw = resp.read()
                return resp.status, (json.loads(raw) if raw else None)
        except urllib.error.HTTPError as e:
            if e.code == 429:
                retry_after = int(e.headers.get("Retry-After", "60"))
                print(f"   rate limited, waiting {retry_after}s...")
                time.sleep(retry_after + 1)
                continue
            raw = e.read()
            try:
                return e.code, json.loads(raw)
            except json.JSONDecodeError:
                return e.code, raw.decode("utf-8", "replace")
    raise RuntimeError(f"gave up on {method} {path} after repeated 429s")


def register_or_login(email, password, display_name):
    status, body = request("POST", "/api/v1/auth/register",
                            body={"email": email, "password": password, "displayName": display_name})
    if status == 201:
        return body["accessToken"]
    status, body = request("POST", "/api/v1/auth/login", body={"email": email, "password": password})
    if status != 200:
        raise RuntimeError(f"could not register or log in {email}: {status} {body}")
    return body["accessToken"]


def update_profile(token, city, state):
    status, body = request("PUT", "/api/v1/me", token=token, body={
        "city": city, "state": state, "preferredLanguage": "en",
    })
    if status != 200:
        raise RuntimeError(f"profile update failed: {status} {body}")


def create_vehicle(token, spec, vehicle_type):
    body = {
        "nickname": spec["nickname"], "make": spec["make"], "model": spec["model"],
        "type": vehicle_type, "registrationNo": spec["registrationNo"],
        "purchasePrice": 85000 if vehicle_type == "PETROL" else 145000,
        "purchaseDate": (datetime.now(timezone.utc) - timedelta(days=400)).date().isoformat(),
        "currentOdometer": 8000, "serviceIntervalKm": 3000,
    }
    if vehicle_type == "PETROL":
        body["tankCapacityL"] = spec["tankCapacityL"]
    else:
        body["batteryKwh"] = spec["batteryKwh"]
    status, resp = request("POST", "/api/v1/vehicles", token=token, body=body)
    if status != 201:
        raise RuntimeError(f"vehicle create failed: {status} {resp}")
    return resp["id"]


def list_platforms(token):
    status, body = request("GET", "/api/v1/platforms", token=token)
    if status != 200:
        raise RuntimeError(f"platform list failed: {status} {body}")
    return {p["code"]: p["id"] for p in body}


def log_shift(token, vehicle_id, platform_id, day, odometer_start, is_ev):
    # Alternate lunch/dinner windows - realistic gig-delivery shift shape.
    lunch = random.random() < 0.5
    start_hour = 11 if lunch else 18
    duration_hours = random.uniform(2.5, 5.0)
    start = day.replace(hour=start_hour, minute=random.randint(0, 59), second=0, microsecond=0)
    end = start + timedelta(hours=duration_hours)

    distance_km = round(duration_hours * random.uniform(14, 22), 1)
    orders = max(1, int(duration_hours * random.uniform(2.0, 3.2)))
    per_order = random.uniform(38, 65)
    tips = round(orders * random.uniform(0, 6), 2)
    gross = round(orders * per_order, 2)
    end_odometer = round(odometer_start + distance_km, 1)

    body = {
        "vehicleId": vehicle_id, "platformId": platform_id,
        "startedAt": start.isoformat(), "endedAt": end.isoformat(),
        "grossEarnings": gross, "tips": tips, "ordersCount": orders,
        "startOdometer": odometer_start, "endOdometer": end_odometer,
        "clientUuid": str(uuid.uuid4()),
    }
    status, resp = request("POST", "/api/v1/shifts", token=token, body=body)
    if status != 201:
        raise RuntimeError(f"shift create failed: {status} {resp}")
    return end_odometer


def log_fuel(token, vehicle_id, when, odometer, litres, is_full):
    price_per_litre = round(random.uniform(103, 107), 2)
    body = {
        "vehicleId": vehicle_id, "filledAt": when.isoformat(), "odometer": odometer,
        "litres": litres, "pricePerLitre": price_per_litre,
        "totalAmount": round(litres * price_per_litre, 2),
        "isTankFull": is_full, "stationName": "Local fuel station",
        "clientUuid": str(uuid.uuid4()),
    }
    status, resp = request("POST", "/api/v1/fuel-entries", token=token, body=body)
    if status != 201:
        raise RuntimeError(f"fuel entry failed: {status} {resp}")


def log_charge(token, vehicle_id, when, odometer):
    soc_before = random.uniform(15, 40)
    soc_after = random.uniform(85, 100)
    body = {
        "vehicleId": vehicle_id, "chargedAt": when.isoformat(), "odometer": odometer,
        "unitsKwh": round(random.uniform(2.0, 3.5), 2), "tariffPerUnit": round(random.uniform(7, 9), 2),
        "socBeforePct": round(soc_before, 1), "socAfterPct": round(soc_after, 1),
        "source": "HOME", "clientUuid": str(uuid.uuid4()),
    }
    status, resp = request("POST", "/api/v1/charge-entries", token=token, body=body)
    if status != 201:
        raise RuntimeError(f"charge entry failed: {status} {resp}")


def log_expense(token, vehicle_id, when, category, amount, description):
    body = {
        "vehicleId": vehicle_id, "category": category, "amount": amount,
        "incurredAt": when.isoformat(), "description": description,
        "clientUuid": str(uuid.uuid4()),
    }
    status, resp = request("POST", "/api/v1/expenses", token=token, body=body)
    if status != 201:
        raise RuntimeError(f"expense create failed: {status} {resp}")


def seed_rider(spec):
    print(f"-- {spec['displayName']} ({spec['city']}) --")
    token = register_or_login(spec["email"], spec["password"], spec["displayName"])
    update_profile(token, spec["city"], spec["state"])
    vehicle_id = create_vehicle(token, spec["vehicle"], spec["vehicle_type"])
    platforms = list_platforms(token)
    platform_codes = list(platforms.keys())

    is_ev = spec["vehicle_type"] == "EV"
    odometer = 8000.0
    litres_since_full = 0.0
    km_since_energy_event = 0.0
    today = datetime.now(timezone.utc).replace(hour=0, minute=0, second=0, microsecond=0)
    start_day = today - timedelta(days=DAYS_OF_HISTORY)

    shifts_logged = 0
    energy_events = 0
    expenses_logged = 0

    day = start_day
    while day < today:
        if random.random() < SHIFT_ODDS:
            platform_id = platforms[random.choice(platform_codes)]
            before = odometer
            odometer = log_shift(token, vehicle_id, platform_id, day, odometer, is_ev)
            shifts_logged += 1
            km_since_energy_event += odometer - before

            if is_ev and km_since_energy_event >= random.uniform(45, 70):
                log_charge(token, vehicle_id, day.replace(hour=22), odometer)
                km_since_energy_event = 0.0
                energy_events += 1
            elif not is_ev and km_since_energy_event >= random.uniform(140, 220):
                litres = round(km_since_energy_event / random.uniform(42, 52), 2)
                log_fuel(token, vehicle_id, day.replace(hour=20), odometer, litres, True)
                km_since_energy_event = 0.0
                energy_events += 1

        if day.day in (5, 20):
            category, amount, desc = random.choice([
                ("INSURANCE", round(random.uniform(300, 600), 2), "Monthly insurance instalment"),
                ("PHONE_DATA", round(random.uniform(150, 300), 2), "Mobile data recharge"),
                ("MAINTENANCE", round(random.uniform(200, 900), 2), "Routine service/parts"),
            ])
            log_expense(token, vehicle_id, day.replace(hour=10), category, amount, desc)
            expenses_logged += 1

        day += timedelta(days=1)

    print(f"   {shifts_logged} shifts, {energy_events} {'charge' if is_ev else 'fuel'} entries, "
          f"{expenses_logged} expenses, ending odometer {odometer:.1f} km")


def main():
    print(f"Seeding {BASE_URL} with {DAYS_OF_HISTORY} days of data for {len(RIDERS)} riders...")
    for spec in RIDERS:
        seed_rider(spec)
    print("Done. Log in as any of the seeded emails (see RIDERS in this script) to explore the data.")


if __name__ == "__main__":
    main()
