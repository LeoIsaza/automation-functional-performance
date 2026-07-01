# Templates de archivos Karate

## 1. Body request (`functional/request/<action>Body.json`)

```json
{
  "campo1": "valor1",
  "campo2": "valor2"
}
```
Extraído directamente del `--body` o `--data` del curl.

---

## 2. Data funcional — solo caso exitoso (`functional/data/<action>/<action>.json`)

```json
[
  {
    "case": "TESTCASE: Validar <acción> exitosa",
    "campo1": "'valor1'",
    "campo2": "'valor2'",
    "expectedStatus": 201
  }
]
```

---

## 2b. Data structure — nulos y vacíos (`structure/data/<action>/<action>.json`)

```json
[
  {
    "case": "TESTCASE: Validar <acción> con campo2 nulo",
    "campo1": "'valor1'",
    "campo2": "null",
    "expectedStatus": 201
  },
  {
    "case": "TESTCASE: Validar <acción> con campo1 nulo",
    "campo1": "null",
    "campo2": "'valor2'",
    "expectedStatus": 201
  },
  {
    "case": "TESTCASE: Validar <acción> con campos vacíos",
    "campo1": "''",
    "campo2": "''",
    "expectedStatus": 201
  },
  {
    "case": "TESTCASE: Validar <acción> con campos nulos",
    "campo1": "null",
    "campo2": "null",
    "expectedStatus": 201
  },
  {
    "case": "TESTCASE: Validar <acción> con campo1 vacío",
    "campo1": "''",
    "campo2": "'valor2'",
    "expectedStatus": 201
  }
]
```

**Reglas de valores en el JSON de datos:**
- Strings con valor → `"'miValor'"` (comillas simples dentro del JSON)
- Strings vacíos → `"''"`
- Nulos → `"null"` (string literal, Karate lo interpreta como null)
- Números → sin comillas extra: `1`, `200`
- Variables del env → sin comillas: `"data.usuario"`

---

## 3. Feature funcional POST (`functional/feature/create<Entity>.feature`)

```karate
@<folderName>Services
Feature: Test API create <Entity>

  Background:
    * url url<EntityPascal>
    And def create<Entity>Body = read('classpath:integration/features/<folderName>/functional/request/create<Entity>Body.json')

  Scenario Outline: Create new <entity> _ <case>
    Given path '<endpointPath>'
    And header X-HeaderName = 'HeaderValue'
    * set create<Entity>Body.campo1 = <campo1>
    * set create<Entity>Body.campo2 = <campo2>
    And request create<Entity>Body
    When method POST
    Then status <expectedStatus>
    And match response.campo1 == <campo1>
    And match response.campo2 == <campo2>

    Examples:
      | read('classpath:integration/features/<folderName>/functional/data/create<Entity>s/create<Entity>.json') |
```

---

## 3b. Feature structure POST (`structure/feature/create<Entity>.feature`)

```karate
@<folderName>Services
Feature: Test Structure create <Entity>

  Background:
    * url url<EntityPascal>
    And def create<Entity>Body = read('classpath:integration/features/<folderName>/functional/request/create<Entity>Body.json')

  Scenario Outline: Create <entity> structure validation _ <case>
    Given path '<endpointPath>'
    And header X-HeaderName = 'HeaderValue'
    * set create<Entity>Body.campo1 = <campo1>
    * set create<Entity>Body.campo2 = <campo2>
    And request create<Entity>Body
    When method POST
    Then status <expectedStatus>

    Examples:
      | read('classpath:integration/features/<folderName>/structure/data/create<Entity>s/create<Entity>.json') |
```

---

## 4. Feature funcional GET (`functional/feature/query<Entity>.feature`)

```karate
@<folderName>Services
Feature: Test API Get <Entity>

  Background:
    * url url<EntityPascal>

  Scenario Outline: Get <entity> by ID _ <case>
    Given path '<endpointPath>', <entityId>
    When method GET
    Then status <expectedStatus>
    And match response.id == <entityId>
    And match response.campo1 != null

    Examples:
      | read('classpath:integration/features/<folderName>/functional/data/query<Entity>s/query<Entity>.json') |

  Scenario Outline: Get <entity> by ID Failed _ <case>
    Given path '<endpointPath>', <entityId>
    When method GET
    Then status <expectedStatus>
    And match response.id == '#notpresent'

    Examples:
      | read('classpath:integration/features/<folderName>/functional/data/query<Entity>s/query<Entity>Failed.json') |
```

---

## 5. CSV de performance (`performance/data/<action>/<action>.csv`)

```csv
campo1,campo2,campo3
Valor1,user1,email1@test.com
Valor2,user2,email2@test.com
...
```
Generar 30 filas numeradas incrementalmente.

---

## 6. Feature de performance (`performance/feature/<action>.feature`)

```karate
Feature: Performance Test API <action> <Entity>

  Background:
    * url url<EntityPascal>
    And def create<Entity>Body = read('classpath:integration/features/<folderName>/functional/request/create<Entity>Body.json')
    * def util = Java.type('integration.Utils')

  @performance=<action><Entity>
  Scenario: Performance <Action> <Entity>
    Given path '<endpointPath>'
    And header X-HeaderName = 'HeaderValue'
    * def campo1 = karate.get('__gatling.campo1','Prueba')
    * def campo2 = karate.get('__gatling.campo2','Prueba') + util.getCont()
    * set create<Entity>Body.campo1 = campo1
    * set create<Entity>Body.campo2 = campo2
    And request create<Entity>Body
    When method POST
    Then status 201
    * util.guardarDatos( ' ______REQUEST '+ karate.pretty(create<Entity>Body) +' _____RESPONSE ' +karate.pretty(response))
    And match response.campo1 == campo1
```

---

## 7. Simulación Gatling (`simulations/<folderName>/<Action><Entity>Simulation.scala`)

```scala
package simulations.<folderName>

import com.intuit.karate.gatling.PreDef.{karateFeature, karateProtocol}
import io.gatling.core.Predef.{Simulation, configuration, constantUsersPerSec, csv, openInjectionProfileFactory, scenario}

import scala.concurrent.duration.DurationInt
import scala.language.postfixOps

class <Action><Entity>Simulation extends Simulation {

  val feed = csv("integration/features/<folderName>/performance/data/<action><Entity>s/<action><Entity>.csv").circular

  val <scenarioVar> = scenario("<Action> <Entity>")
    .feed(feed)
    .exec(karateFeature("classpath:integration/features/<folderName>/performance/feature/<action><Entity>s.feature@performance=<action><Entity>"))

  val protocol = karateProtocol(
  )

  protocol.runner.karateEnv("perf")
  setUp(
    <scenarioVar>.inject(
      constantUsersPerSec(3) during (20 seconds),
      constantUsersPerSec(4) during (20 seconds),
      constantUsersPerSec(5) during (20 seconds),
      constantUsersPerSec(6) during (20 seconds)
    ).protocols(protocol)
  ).maxDuration(5.minutes)
}
```

---

## 8. Env file (agregar en cada archivo)

```json
"url<EntityPascal>": "https://base-url.com",
```
