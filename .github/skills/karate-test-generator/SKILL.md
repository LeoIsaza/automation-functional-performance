---
name: karate-test-generator
description: "Genera la estructura completa de pruebas Karate (funcional + performance) a partir de un curl o request de Postman. Usa cuando el usuario comparta un curl, request, endpoint o pida crear una feature de Karate, generar estructura de pruebas, crear tests de API, o agregar un nuevo endpoint al proyecto."
argument-hint: "Pega aquí el curl o request de Postman (método, URL, headers, body)"
user-invocable: true
---

# Karate Test Generator

Skill para generar automáticamente la estructura completa de pruebas **funcionales y de performance** en este proyecto Karate + Gatling, a partir de un curl o request de Postman.

## Cuando usar este skill

- El usuario pega un `curl` o request de Postman
- El usuario pide "crea la estructura para el endpoint X"
- El usuario pide "agrega tests para el servicio X"
- El usuario quiere seguir el mismo patrón que `features/customers/`

## Procedimiento

### 1. Analizar el curl/request

Extrae los siguientes datos del curl proporcionado:

| Campo | Descripción |
|-------|-------------|
| `METHOD` | HTTP method (GET, POST, PUT, DELETE, PATCH) |
| `BASE_URL` | URL base sin el path (ej: `https://jsonplaceholder.typicode.com`) |
| `ENDPOINT_PATH` | Segmentos del path (ej: `users`, `customers/orders`) |
| `FOLDER_NAME` | Último segmento del path, en minúsculas (ej: `users`) |
| `HEADERS` | Todos los headers del curl |
| `BODY` | Body JSON si existe |
| `EXPECTED_STATUS` | Inferir del método: POST→201, GET/PUT/PATCH/DELETE→200 |

> Si hay ambigüedad (ej: path con múltiples segmentos, variables en la URL), pregunta al usuario antes de continuar.

### 2. Preguntar confirmación de estructura

Antes de crear archivos, muestra al usuario:
- El `FOLDER_NAME` que se usará
- El `BASE_URL` que se agregará a los env files
- Los headers identificados
- El body template que se usará

Pregunta: **"¿La estructura es correcta o deseas modificar algo antes de crear los archivos?"**

### 3. Crear directorios

```
src/test/java/integration/features/<FOLDER_NAME>/
├── functional/
│   ├── feature/
│   ├── data/<VERB>s/           (ej: createUsers, queryUsers)
│   └── request/
├── structure/
│   ├── feature/
│   └── data/<VERB>s/
└── performance/
    ├── feature/
    └── data/<VERB>s/

src/test/java/simulations/<FOLDER_NAME>/
```

Usa PowerShell para crearlos todos de una vez. Consulta la referencia de comandos: [./references/commands.md](./references/commands.md)

### 4. Crear archivos funcionales

Sigue las plantillas en [./references/templates.md](./references/templates.md):

- `functional/request/<action>Body.json` → Body del curl (si existe)
- `functional/data/<action>/<action>.json` → **Solo el caso exitoso** (1 caso)
- `functional/feature/<action>.feature` → Feature Karate con headers del curl + validaciones de response

**Reglas para el feature funcional:**
- Tag: `@<folderName>Services`
- `Background`: `* url url<FolderNamePascal>` + leer el body si existe
- Headers del curl van en el Scenario como `And header X-Header = 'value'`
- `Scenario Outline` con `Examples` leyendo del JSON de datos
- Validaciones completas del response (status + campos)

### 4b. Crear archivos de structure

- `structure/data/<action>/<action>.json` → **Solo casos de nulos y vacíos** (mínimo 5 casos)
- `structure/feature/<action>.feature` → Feature enfocada en validación de estructura/campos

**Reglas para el feature de structure:**
- Mismo tag: `@<folderName>Services`
- Reutiliza el `request/<action>Body.json` de `functional/`
- Los scenarios validan el comportamiento ante campos nulos, vacíos y combinaciones
- Las validaciones del response son mínimas (solo status), ya que el foco es la estructura del request

### 5. Crear archivos de performance

- `performance/data/<action>/<action>.csv` → 30 filas de datos de prueba
- `performance/feature/<action>.feature` → Feature con `@performance=<action>` y datos de Gatling

**Reglas para el feature de performance:**
- Reusar el body request de `functional/request/`
- Usar `karate.get('__gatling.<campo>','default')` para leer del feed CSV
- Llamar `util.guardarDatos(...)` para logging
- Tag obligatorio: `@performance=<action>`

### 6. Crear simulación Gatling (Scala)

Archivo: `src/test/java/simulations/<FOLDER_NAME>/<ActionPascal>Simulation.scala`

- Package: `simulations.<folderName>`
- Feed desde el CSV de performance
- Rampa estándar: 3→4→5→6 TPS (20 seg cada una)
- `maxDuration(5.minutes)`
- `protocol.runner.karateEnv("perf")`

### 7. Actualizar archivos de ambiente ⚠️ OBLIGATORIO

**SIEMPRE** verificar y agregar `"url<FolderNamePascal>": "<BASE_URL>"` en los 4 env files, incluso si la carpeta ya existía de ejecuciones anteriores. Leer el contenido actual antes de editar para no duplicar.

Archivos a actualizar:
- `src/test/java/integration/env/env_qa.json`
- `src/test/java/integration/env/env_dev.json`
- `src/test/java/integration/env/env_performance.json`
- `src/test/java/integration/env/env_prod.json`

Si la clave ya existe → no modificar. Si no existe → agregar junto a las otras `url*`.

### 8. Resumen final

Al terminar, muestra:
- Árbol de archivos creados
- Variables de ambiente agregadas
- Comando Maven para ejecutar solo esta feature: `mvn test -Dkarate.options="--tags @<folderName>Services"`
- Comando Gatling para performance: `mvn gatling:test -Dgatling.simulationClass=simulations.<folderName>.<ActionPascal>Simulation`

## Mejoras y personalización

## El usuario puede pedir ajustes en cualquier ## momento:
## - Agregar más casos de prueba al JSON de ## datos
## - Cambiar la rampa de carga de Gatling
## - Agregar validaciones extra al feature
## - Cambiar el nombre de la carpeta
## - Añadir más métodos HTTP (GET + POST para ## el mismo endpoint)

Siempre confirma los cambios antes de sobrescribir archivos existentes.
