#!/usr/bin/env python3
"""
Karate Feature Generator
Parses a curl/Postman request and generates the full Karate + Gatling test structure.

Usage:
  python generate_feature.py --curl "curl -X POST 'https://...' --header '...' --body '{...}'"
  python generate_feature.py --curl-file curl.txt
"""

import argparse
import json
import os
import re
import sys


# ---------------------------------------------------------------------------
# Curl parser
# ---------------------------------------------------------------------------

def parse_curl(raw: str) -> dict:
    raw = raw.replace("\\\n", " ").replace("\\", " ")

    # Method
    method_match = re.search(r"-X\s+([A-Z]+)|--request\s+([A-Z]+)", raw, re.IGNORECASE)
    if method_match:
        method = (method_match.group(1) or method_match.group(2)).upper()
    elif "--data" in raw or "--body" in raw or "-d " in raw:
        method = "POST"
    else:
        method = "GET"

    # URL — accept both curl and postman request formats
    url_match = re.search(r"(?:curl\s+|request\s+)['\"]?(https?://[^\s'\"]+)['\"]?", raw)
    if not url_match:
        url_match = re.search(r"['\"]?(https?://[^\s'\"]+)['\"]?", raw)
    if not url_match:
        sys.exit("ERROR: No se pudo extraer la URL del curl.")
    url = url_match.group(1).rstrip("/")

    # Split base_url / path
    url_parts = re.match(r"(https?://[^/]+)(.*)", url)
    base_url = url_parts.group(1)
    path = url_parts.group(2).strip("/") if url_parts.group(2) else ""

    # Folder name = first path segment (ignore path params like /10)
    path_segments = [s for s in path.split("/") if s and not s.isdigit() and not s.startswith("{")]
    folder_name = path_segments[-1] if path_segments else "endpoint"

    # Headers
    headers = {}
    for h in re.findall(r"--header\s+['\"]([^'\"]+)['\"]", raw):
        if ":" in h:
            k, v = h.split(":", 1)
            headers[k.strip()] = v.strip()

    # Body
    body_match = re.search(r"(?:--body|--data|-d)\s+'([^']+)'", raw, re.DOTALL)
    if not body_match:
        body_match = re.search(r'(?:--body|--data|-d)\s+"([^"]+)"', raw, re.DOTALL)
    body = {}
    if body_match:
        try:
            body = json.loads(body_match.group(1))
        except json.JSONDecodeError:
            pass

    # Expected status
    status_map = {"POST": 201, "GET": 200, "PUT": 200, "PATCH": 200, "DELETE": 200}
    expected_status = status_map.get(method, 200)

    return {
        "method": method,
        "base_url": base_url,
        "path": path,
        "folder_name": folder_name,
        "entity": folder_name.rstrip("s").capitalize(),   # users -> User
        "headers": headers,
        "body": body,
        "body_fields": list(body.keys()),
        "expected_status": expected_status,
    }


# ---------------------------------------------------------------------------
# Helpers
# ---------------------------------------------------------------------------

def pascal(s: str) -> str:
    return s[0].upper() + s[1:]


def verb(method: str) -> str:
    return {"POST": "create", "GET": "query", "PUT": "update",
            "PATCH": "update", "DELETE": "delete"}.get(method, "call")


def make_dirs(*paths):
    for p in paths:
        os.makedirs(p, exist_ok=True)


def write(path: str, content: str):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        f.write(content)
    print(f"  [+] {path}")


# ---------------------------------------------------------------------------
# File generators
# ---------------------------------------------------------------------------

BASE = "src/test/java/integration/features"
SIM_BASE = "src/test/java/simulations"


def gen_request_body(ctx: dict):
    path = f"{BASE}/{ctx['folder_name']}/functional/request/{ctx['action']}{pascal(ctx['entity'])}Body.json"
    write(path, json.dumps(ctx["body"], indent=2, ensure_ascii=False) + "\n")


def gen_functional_data_post(ctx: dict):
    fields = ctx["body_fields"]
    ok_case = {
        "case": f"TESTCASE: Validar {ctx['action']}  de {ctx['entity'].lower()} exitosa"
    }
    for f in fields:
        ok_case[f] = f"'{ctx['body'].get(f, 'valor')}'"
    ok_case["expectedStatus"] = ctx["expected_status"]

    path = (f"{BASE}/{ctx['folder_name']}/functional/data"
            f"/{ctx['action']}{pascal(ctx['entity'])}s/{ctx['action']}{pascal(ctx['entity'])}.json")
    write(path, json.dumps([ok_case], indent=2, ensure_ascii=False) + "\n")


def gen_structure_data_post(ctx: dict):
    fields = ctx["body_fields"]
    cases = []
    for f in fields:
        case = {"case": f"TESTCASE: Validar {ctx['action']} con {f} nulo"}
        for ff in fields:
            case[ff] = f"'{ctx['body'].get(ff, 'valor')}'" if ff != f else "null"
        case["expectedStatus"] = ctx["expected_status"]
        cases.append(case)

    # all empty
    empty = {"case": f"TESTCASE: Validar {ctx['action']} con campos vacíos"}
    for f in fields:
        empty[f] = "''"
    empty["expectedStatus"] = ctx["expected_status"]
    cases.append(empty)

    # all null
    null_case = {"case": f"TESTCASE: Validar {ctx['action']} con campos nulos"}
    for f in fields:
        null_case[f] = "null"
    null_case["expectedStatus"] = ctx["expected_status"]
    cases.append(null_case)

    path = (f"{BASE}/{ctx['folder_name']}/structure/data"
            f"/{ctx['action']}{pascal(ctx['entity'])}s/{ctx['action']}{pascal(ctx['entity'])}.json")
    write(path, json.dumps(cases, indent=2, ensure_ascii=False) + "\n")


def _header_lines(headers: dict, indent="    ") -> str:
    lines = []
    for k, v in headers.items():
        if k.lower() == "content-type":
            continue
        lines.append(f"{indent}And header {k} = '{v}'")
    return "\n".join(lines)


def gen_functional_feature_post(ctx: dict):
    folder = ctx["folder_name"]
    entity = pascal(ctx["entity"])
    action = ctx["action"]
    fields = ctx["body_fields"]
    headers = _header_lines(ctx["headers"])
    set_lines = "\n".join(
        f"    * set {action}{entity}Body.{f} = <{f}>" for f in fields
    )
    match_lines = "\n".join(
        f"    And match response.{f} == <{f}>" for f in fields
    )

    content = f"""\
@{folder}Services
Feature: Test API {action} {entity}

  Background:
    * url url{entity}
    And def {action}{entity}Body = read('classpath:integration/features/{folder}/functional/request/{action}{entity}Body.json')

  Scenario Outline: {pascal(action)} new {ctx['entity'].lower()} _ <case>
    Given path '{folder}'
{headers}
{set_lines}
    And request {action}{entity}Body
    When method {ctx['method']}
    Then status <expectedStatus>
{match_lines}

    Examples:
      | read('classpath:integration/features/{folder}/functional/data/{action}{entity}s/{action}{entity}.json') |
"""
    path = f"{BASE}/{folder}/functional/feature/{action}{entity}s.feature"
    write(path, content)


def gen_structure_feature_post(ctx: dict):
    folder = ctx["folder_name"]
    entity = pascal(ctx["entity"])
    action = ctx["action"]
    fields = ctx["body_fields"]
    headers = _header_lines(ctx["headers"])
    set_lines = "\n".join(
        f"    * set {action}{entity}Body.{f} = <{f}>" for f in fields
    )

    content = f"""\
@{folder}Services
Feature: Test Structure {action} {entity}

  Background:
    * url url{entity}
    And def {action}{entity}Body = read('classpath:integration/features/{folder}/functional/request/{action}{entity}Body.json')

  Scenario Outline: {pascal(action)} {ctx['entity'].lower()} structure validation _ <case>
    Given path '{folder}'
{headers}
{set_lines}
    And request {action}{entity}Body
    When method {ctx['method']}
    Then status <expectedStatus>

    Examples:
      | read('classpath:integration/features/{folder}/structure/data/{action}{entity}s/{action}{entity}.json') |
"""
    path = f"{BASE}/{folder}/structure/feature/{action}{entity}s.feature"
    write(path, content)


def gen_functional_data_get(ctx: dict):
    folder = ctx["folder_name"]
    entity = pascal(ctx["entity"])
    action = ctx["action"]

    ok_data = [
        {"case": f"TESTCASE: Validar consulta de {ctx['entity'].lower()} exitosa", "entityId": 1, "expectedStatus": 200},
        {"case": "TESTCASE: Validar que no se presente desbordamiento de variables", "entityId": 10, "expectedStatus": 200},
    ]
    fail_data = [
        {"case": f"TESTCASE: Validar que al no encontrar un {ctx['entity'].lower()} devuelva vacío", "entityId": "10000", "expectedStatus": 404},
        {"case": "TESTCASE: Validar que al enviar un valor no numérico se maneje la excepción", "entityId": "'23L'", "expectedStatus": 404},
        {"case": "TESTCASE: Validar que se manejen caracteres especiales", "entityId": "'1000#'", "expectedStatus": 404},
    ]

    base_path = f"{BASE}/{folder}/functional/data/{action}{entity}s"
    write(f"{base_path}/{action}{entity}.json", json.dumps(ok_data, indent=2, ensure_ascii=False) + "\n")
    write(f"{base_path}/{action}{entity}Failed.json", json.dumps(fail_data, indent=2, ensure_ascii=False) + "\n")


def gen_structure_data_get(ctx: dict):
    folder = ctx["folder_name"]
    entity = pascal(ctx["entity"])
    action = ctx["action"]

    cases = [
        {"case": "TESTCASE: Validar consulta con ID nulo", "entityId": "null", "expectedStatus": 404},
        {"case": "TESTCASE: Validar consulta con ID vacío", "entityId": "''", "expectedStatus": 404},
        {"case": "TESTCASE: Validar consulta con ID negativo", "entityId": "-1", "expectedStatus": 404},
        {"case": "TESTCASE: Validar consulta con ID cero", "entityId": "0", "expectedStatus": 404},
        {"case": "TESTCASE: Validar consulta con ID con espacios", "entityId": "' '", "expectedStatus": 404},
    ]
    path = f"{BASE}/{folder}/structure/data/{action}{entity}s/{action}{entity}.json"
    write(path, json.dumps(cases, indent=2, ensure_ascii=False) + "\n")


def gen_functional_feature_get(ctx: dict):
    folder = ctx["folder_name"]
    entity = pascal(ctx["entity"])
    action = ctx["action"]
    headers = _header_lines(ctx["headers"])

    content = f"""\
@{folder}Services
Feature: Test API Get {entity}

  Background:
    * url url{entity}

  Scenario Outline: Get {ctx['entity'].lower()} by ID _ <case>
    Given path '{folder}', <entityId>
{headers}
    When method GET
    Then status <expectedStatus>
    And match response.id == <entityId>
    And match response.name != null

    Examples:
      | read('classpath:integration/features/{folder}/functional/data/{action}{entity}s/{action}{entity}.json') |

  Scenario Outline: Get {ctx['entity'].lower()} by ID Failed _ <case>
    Given path '{folder}', <entityId>
{headers}
    When method GET
    Then status <expectedStatus>
    And match response.id == '#notpresent'
    And match response.name == '#notpresent'

    Examples:
      | read('classpath:integration/features/{folder}/functional/data/{action}{entity}s/{action}{entity}Failed.json') |
"""
    path = f"{BASE}/{folder}/functional/feature/{action}{entity}s.feature"
    write(path, content)


def gen_structure_feature_get(ctx: dict):
    folder = ctx["folder_name"]
    entity = pascal(ctx["entity"])
    action = ctx["action"]
    headers = _header_lines(ctx["headers"])

    content = f"""\
@{folder}Services
Feature: Test Structure Get {entity}

  Background:
    * url url{entity}

  Scenario Outline: Get {ctx['entity'].lower()} structure validation _ <case>
    Given path '{folder}', <entityId>
{headers}
    When method GET
    Then status <expectedStatus>

    Examples:
      | read('classpath:integration/features/{folder}/structure/data/{action}{entity}s/{action}{entity}.json') |
"""
    path = f"{BASE}/{folder}/structure/feature/{action}{entity}s.feature"
    write(path, content)


def gen_performance_csv_post(ctx: dict):
    fields = ctx["body_fields"]
    rows = [",".join(fields)]
    for i in range(1, 31):
        row = []
        for f in fields:
            base_val = ctx["body"].get(f, f)
            row.append(f"{base_val}{i}")
        rows.append(",".join(row))
    path = (f"{BASE}/{ctx['folder_name']}/performance/data"
            f"/{ctx['action']}{pascal(ctx['entity'])}s/{ctx['action']}{pascal(ctx['entity'])}.csv")
    write(path, "\n".join(rows) + "\n")


def gen_performance_csv_get(ctx: dict):
    rows = ["userId"] + [str((i % 10) + 1) for i in range(30)]
    path = (f"{BASE}/{ctx['folder_name']}/performance/data"
            f"/{ctx['action']}{pascal(ctx['entity'])}s/{ctx['action']}{pascal(ctx['entity'])}.csv")
    write(path, "\n".join(rows) + "\n")


def gen_performance_feature_post(ctx: dict):
    folder = ctx["folder_name"]
    entity = pascal(ctx["entity"])
    action = ctx["action"]
    fields = ctx["body_fields"]
    headers = _header_lines(ctx["headers"])
    gatling_lines = "\n".join(
        f"    * def {f} = karate.get('__gatling.{f}','Prueba') + util.getCont()"
        if i == 0 else
        f"    * def {f} = karate.get('__gatling.{f}','Prueba')"
        for i, f in enumerate(fields)
    )
    set_lines = "\n".join(f"    * set {action}{entity}Body.{f} = {f}" for f in fields)
    match_lines = "\n".join(f"    And match response.{f} == {f}" for f in fields)

    content = f"""\
Feature: Performance Test API {action} {entity}

  Background:
    * url url{entity}
    And def {action}{entity}Body = read('classpath:integration/features/{folder}/functional/request/{action}{entity}Body.json')
    * def util = Java.type('integration.Utils')

  @performance={action}{entity}
  Scenario: Performance {pascal(action)} {entity}
    Given path '{folder}'
{headers}
{gatling_lines}
{set_lines}
    And request {action}{entity}Body
    When method {ctx['method']}
    Then status {ctx['expected_status']}
    * util.guardarDatos( ' ______REQUEST '+ karate.pretty({action}{entity}Body) +' _____RESPONSE ' +karate.pretty(response))
{match_lines}
"""
    path = f"{BASE}/{folder}/performance/feature/{action}{entity}s.feature"
    write(path, content)


def gen_performance_feature_get(ctx: dict):
    folder = ctx["folder_name"]
    entity = pascal(ctx["entity"])
    action = ctx["action"]
    headers = _header_lines(ctx["headers"])

    content = f"""\
Feature: Performance Test API Get {entity}

  Background:
    * url url{entity}
    * def util = Java.type('integration.Utils')

  @performance={action}{entity}
  Scenario: Performance Get {entity}
    Given path '{folder}', __gatling.userId
{headers}
    When method GET
    Then status 200
    * util.guardarDatos( ' ______RESPONSE ' + karate.pretty(response))
    And match response.id != null
    And match response.name != null
"""
    path = f"{BASE}/{folder}/performance/feature/{action}{entity}s.feature"
    write(path, content)


def gen_simulation(ctx: dict):
    folder = ctx["folder_name"]
    entity = pascal(ctx["entity"])
    action = ctx["action"]
    sim_class = f"{pascal(action)}{entity}Simulation"
    scenario_name = f"{pascal(action)} {entity}"
    csv_field = "userId" if ctx["method"] == "GET" else ctx["body_fields"][0] if ctx["body_fields"] else "id"

    content = f"""\
package simulations.{folder}

import com.intuit.karate.gatling.PreDef.{{karateFeature, karateProtocol}}
import io.gatling.core.Predef.{{Simulation, configuration, constantUsersPerSec, csv, openInjectionProfileFactory, scenario}}

import scala.concurrent.duration.DurationInt
import scala.language.postfixOps

class {sim_class} extends Simulation {{

  val feed = csv("integration/features/{folder}/performance/data/{action}{entity}s/{action}{entity}.csv").circular

  val run{entity} = scenario("{scenario_name}")
    .feed(feed)
    .exec(karateFeature("classpath:integration/features/{folder}/performance/feature/{action}{entity}s.feature@performance={action}{entity}"))

  val protocol = karateProtocol(
  )

  protocol.runner.karateEnv("perf")
  setUp(
    run{entity}.inject(
      constantUsersPerSec(3) during (20 seconds),
      constantUsersPerSec(4) during (20 seconds),
      constantUsersPerSec(5) during (20 seconds),
      constantUsersPerSec(6) during (20 seconds)
    ).protocols(protocol)
  ).maxDuration(5.minutes)
}}
"""
    path = f"{SIM_BASE}/{folder}/{sim_class}.scala"
    write(path, content)


def update_env_files(ctx: dict):
    env_dir = "src/test/java/integration/env"
    env_files = [f for f in os.listdir(env_dir) if f.endswith(".json")] if os.path.isdir(env_dir) else []
    entity = pascal(ctx["entity"])
    key = f"url{entity}"
    value = ctx["base_url"]

    for fname in env_files:
        fpath = os.path.join(env_dir, fname)
        with open(fpath, "r", encoding="utf-8") as f:
            content = f.read()
        if key in content:
            print(f"  [=] {fpath} ya tiene {key}")
            continue
        # Insert after first {
        new_content = content.replace("{", f'{{\n  "{key}":"{value}",', 1)
        with open(fpath, "w", encoding="utf-8") as f:
            f.write(new_content)
        print(f"  [+] {fpath} → {key}")


# ---------------------------------------------------------------------------
# Main
# ---------------------------------------------------------------------------

def main():
    parser = argparse.ArgumentParser(description="Karate Feature Generator")
    group = parser.add_mutually_exclusive_group(required=True)
    group.add_argument("--curl", help="Curl string inline")
    group.add_argument("--curl-file", help="Path to file containing the curl")
    args = parser.parse_args()

    raw = args.curl if args.curl else open(args.curl_file, encoding="utf-8").read()

    ctx = parse_curl(raw)
    ctx["action"] = verb(ctx["method"])

    print(f"\n📋 Curl analizado:")
    print(f"   Método   : {ctx['method']}")
    print(f"   Base URL : {ctx['base_url']}")
    print(f"   Path     : {ctx['path']}")
    print(f"   Carpeta  : {ctx['folder_name']}")
    print(f"   Acción   : {ctx['action']}")
    print(f"   Headers  : {ctx['headers']}")
    print(f"   Body     : {ctx['body']}")
    print(f"\n📁 Generando archivos...\n")

    if ctx["method"] in ("POST", "PUT", "PATCH"):
        gen_request_body(ctx)
        gen_functional_data_post(ctx)
        gen_functional_feature_post(ctx)
        gen_structure_data_post(ctx)
        gen_structure_feature_post(ctx)
        gen_performance_csv_post(ctx)
        gen_performance_feature_post(ctx)
    elif ctx["method"] == "GET":
        gen_functional_data_get(ctx)
        gen_functional_feature_get(ctx)
        gen_structure_data_get(ctx)
        gen_structure_feature_get(ctx)
        gen_performance_csv_get(ctx)
        gen_performance_feature_get(ctx)

    gen_simulation(ctx)
    update_env_files(ctx)

    entity = pascal(ctx["entity"])
    action = ctx["action"]
    sim = f"{pascal(action)}{entity}Simulation"
    print(f"\n✅ Estructura generada para '{ctx['folder_name']}'")
    print(f"\n🚀 Para ejecutar:")
    print(f"   mvn test -Dkarate.env=qa -Dkarate.options=\"--tags @{ctx['folder_name']}Services\"")
    print(f"   mvn gatling:test -Dgatling.simulationClass=simulations.{ctx['folder_name']}.{sim}")


if __name__ == "__main__":
    main()
