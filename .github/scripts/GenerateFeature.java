import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/**
 * Karate Feature Generator — Java standalone (JDK 11+, no external deps)
 *
 * Usage:
 *   javac GenerateFeature.java
 *   java GenerateFeature --curl-file curl.txt
 *   java GenerateFeature --curl "curl -X POST 'https://...'"
 */
public class GenerateFeature {

    static final String BASE    = "src/test/java/integration/features";
    static final String SIM_BASE = "src/test/java/simulations";
    static final String ENV_DIR  = "src/test/java/integration/env";

    // -------------------------------------------------------------------------
    // Entry point
    // -------------------------------------------------------------------------
    public static void main(String[] args) throws Exception {
        String rawCurl = null;
        for (int i = 0; i < args.length - 1; i++) {
            if ("--curl".equals(args[i]))      rawCurl = args[i + 1];
            if ("--curl-file".equals(args[i])) rawCurl = new String(Files.readAllBytes(Paths.get(args[i + 1])));
        }
        if (rawCurl == null) {
            System.err.println("ERROR: Usa --curl '<curl>' o --curl-file <archivo>");
            System.exit(1);
        }

        Map<String, Object> ctx = parseCurl(rawCurl);
        String method = (String) ctx.get("method");
        ctx.put("action", verb(method));

        System.out.println("\n📋 Curl analizado:");
        System.out.println("   Método   : " + ctx.get("method"));
        System.out.println("   Base URL : " + ctx.get("baseUrl"));
        System.out.println("   Path     : " + ctx.get("path"));
        System.out.println("   Carpeta  : " + ctx.get("folderName"));
        System.out.println("   Acción   : " + ctx.get("action"));
        System.out.println("   Headers  : " + ctx.get("headers"));
        System.out.println("   Body     : " + ctx.get("body"));
        System.out.println("\n📁 Generando archivos...\n");

        if ("POST".equals(method) || "PUT".equals(method) || "PATCH".equals(method)) {
            genRequestBody(ctx);
            genFunctionalDataPost(ctx);
            genFunctionalFeaturePost(ctx);
            genStructureDataPost(ctx);
            genStructureFeaturePost(ctx);
            genPerformanceCsvPost(ctx);
            genPerformanceFeaturePost(ctx);
        } else if ("GET".equals(method)) {
            genFunctionalDataGet(ctx);
            genFunctionalFeatureGet(ctx);
            genStructureDataGet(ctx);
            genStructureFeatureGet(ctx);
            genPerformanceCsvGet(ctx);
            genPerformanceFeatureGet(ctx);
        }

        genSimulation(ctx);
        updateEnvFiles(ctx);

        String entity = pascal((String) ctx.get("entity"));
        String action = (String) ctx.get("action");
        String folder = (String) ctx.get("folderName");
        String sim    = pascal(action) + entity + "Simulation";

        System.out.println("\n✅ Estructura generada para '" + folder + "'");
        System.out.println("\n🚀 Para ejecutar:");
        System.out.println("   mvn test -Dkarate.env=qa -Dkarate.options=\"--tags @" + folder + "Services\"");
        System.out.println("   mvn gatling:test -Dgatling.simulationClass=simulations." + folder + "." + sim);
    }

    // -------------------------------------------------------------------------
    // Curl parser
    // -------------------------------------------------------------------------
    @SuppressWarnings("unchecked")
    static Map<String, Object> parseCurl(String raw) {
        raw = raw.replace("\\\n", " ").replace("\\", " ");

        // Method
        String method = "GET";
        Matcher mMethod = Pattern.compile("(?:-X|--request)\\s+([A-Z]+)", Pattern.CASE_INSENSITIVE).matcher(raw);
        if (mMethod.find()) {
            method = mMethod.group(1).toUpperCase();
        } else if (raw.contains("--body") || raw.contains("--data") || raw.contains(" -d ")) {
            method = "POST";
        }

        // URL
        String url = "";
        Matcher mUrl = Pattern.compile("(?:curl\\s+|request\\s+)['\"]?(https?://[^\\s'\"]+)['\"]?").matcher(raw);
        if (!mUrl.find()) {
            mUrl = Pattern.compile("['\"]?(https?://[^\\s'\"]+)['\"]?").matcher(raw);
            mUrl.find();
        }
        if (mUrl.group(1) != null) url = mUrl.group(1).replaceAll("/$", "");

        // Split base / path
        Matcher mParts = Pattern.compile("(https?://[^/]+)(.*)").matcher(url);
        String baseUrl = url, path = "";
        if (mParts.find()) {
            baseUrl = mParts.group(1);
            path    = mParts.group(2).replaceAll("^/", "");
        }

        // Folder name = first non-numeric path segment
        String folderName = "endpoint";
        for (String seg : path.split("/")) {
            if (!seg.isEmpty() && !seg.matches("\\d+") && !seg.startsWith("{")) {
                folderName = seg;
                break;
            }
        }

        // Entity = folderName without trailing 's', capitalized
        String entity = pascal(folderName.replaceAll("s$", ""));

        // Headers
        Map<String, String> headers = new LinkedHashMap<>();
        Matcher mH = Pattern.compile("--header\\s+['\"]([^'\"]+)['\"]").matcher(raw);
        while (mH.find()) {
            String h = mH.group(1);
            int colon = h.indexOf(":");
            if (colon > 0) {
                headers.put(h.substring(0, colon).trim(), h.substring(colon + 1).trim());
            }
        }

        // Body
        Map<String, String> body = new LinkedHashMap<>();
        Matcher mBody = Pattern.compile("(?:--body|--data|-d)\\s+'([^']+)'", Pattern.DOTALL).matcher(raw);
        if (!mBody.find()) {
            mBody = Pattern.compile("(?:--body|--data|-d)\\s+\"([^\"]+)\"", Pattern.DOTALL).matcher(raw);
            mBody.find();
        }
        if (mBody.group() != null && mBody.group(1) != null) {
            String json = mBody.group(1).trim();
            Matcher mField = Pattern.compile("\"([^\"]+)\"\\s*:\\s*\"([^\"]+)\"").matcher(json);
            while (mField.find()) {
                body.put(mField.group(1), mField.group(2));
            }
        }

        // Expected status
        Map<String, Integer> statusMap = new HashMap<>();
        statusMap.put("POST", 201); statusMap.put("GET", 200);
        statusMap.put("PUT", 200);  statusMap.put("PATCH", 200); statusMap.put("DELETE", 200);

        Map<String, Object> ctx = new LinkedHashMap<>();
        ctx.put("method",   method);
        ctx.put("baseUrl",  baseUrl);
        ctx.put("path",     path);
        ctx.put("folderName", folderName);
        ctx.put("entity",   entity);
        ctx.put("headers",  headers);
        ctx.put("body",     body);
        ctx.put("bodyFields", new ArrayList<>(body.keySet()));
        ctx.put("expectedStatus", statusMap.getOrDefault(method, 200));
        return ctx;
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------
    static String pascal(String s) {
        if (s == null || s.isEmpty()) return s;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    static String verb(String method) {
        switch (method) {
            case "POST":   return "create";
            case "GET":    return "query";
            case "PUT":
            case "PATCH":  return "update";
            case "DELETE": return "delete";
            default:       return "call";
        }
    }

    static void write(String path, String content) throws IOException {
        Path p = Paths.get(path);
        Files.createDirectories(p.getParent());
        Files.write(p, content.getBytes("UTF-8"));
        System.out.println("  [+] " + path);
    }

    @SuppressWarnings("unchecked")
    static String headerLines(Map<String, String> headers, String indent) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : headers.entrySet()) {
            if (e.getKey().equalsIgnoreCase("content-type")) continue;
            sb.append(indent).append("And header ").append(e.getKey())
              .append(" = '").append(e.getValue()).append("'\n");
        }
        return sb.toString().replaceAll("\n$", "");
    }

    static String jsonObj(Map<String, String> map) {
        StringBuilder sb = new StringBuilder("{\n");
        List<Map.Entry<String, String>> entries = new ArrayList<>(map.entrySet());
        for (int i = 0; i < entries.size(); i++) {
            sb.append("  \"").append(entries.get(i).getKey()).append("\": \"")
              .append(entries.get(i).getValue()).append("\"");
            if (i < entries.size() - 1) sb.append(",");
            sb.append("\n");
        }
        sb.append("}");
        return sb.toString();
    }

    // -------------------------------------------------------------------------
    // POST generators
    // -------------------------------------------------------------------------
    @SuppressWarnings("unchecked")
    static void genRequestBody(Map<String, Object> ctx) throws IOException {
        String folder = (String) ctx.get("folderName");
        String action = (String) ctx.get("action");
        String entity = (String) ctx.get("entity");
        Map<String, String> body = (Map<String, String>) ctx.get("body");
        String path = BASE + "/" + folder + "/functional/request/" + action + entity + "Body.json";
        write(path, jsonObj(body) + "\n");
    }

    @SuppressWarnings("unchecked")
    static void genFunctionalDataPost(Map<String, Object> ctx) throws IOException {
        String folder = (String) ctx.get("folderName");
        String action = (String) ctx.get("action");
        String entity = (String) ctx.get("entity");
        List<String> fields = (List<String>) ctx.get("bodyFields");
        Map<String, String> body = (Map<String, String>) ctx.get("body");
        int status = (int) ctx.get("expectedStatus");

        StringBuilder sb = new StringBuilder("[\n  {\n");
        sb.append("    \"case\": \"TESTCASE: Validar ").append(action).append(" de ")
          .append(entity.toLowerCase()).append(" exitosa\",\n");
        for (String f : fields) {
            sb.append("    \"").append(f).append("\": \"'").append(body.getOrDefault(f, "valor")).append("'\",\n");
        }
        sb.append("    \"expectedStatus\": ").append(status).append("\n  }\n]\n");

        String path = BASE + "/" + folder + "/functional/data/" + action + entity + "s/" + action + entity + ".json";
        write(path, sb.toString());
    }

    @SuppressWarnings("unchecked")
    static void genStructureDataPost(Map<String, Object> ctx) throws IOException {
        String folder = (String) ctx.get("folderName");
        String action = (String) ctx.get("action");
        String entity = (String) ctx.get("entity");
        List<String> fields = (List<String>) ctx.get("bodyFields");
        Map<String, String> body = (Map<String, String>) ctx.get("body");
        int status = (int) ctx.get("expectedStatus");

        StringBuilder sb = new StringBuilder("[\n");
        List<Map<String, String>> cases = new ArrayList<>();

        for (String nullField : fields) {
            Map<String, String> c = new LinkedHashMap<>();
            c.put("case", "TESTCASE: Validar " + action + " con " + nullField + " nulo");
            for (String f : fields) {
                c.put(f, f.equals(nullField) ? "null" : "'" + body.getOrDefault(f, "valor") + "'");
            }
            c.put("expectedStatus", String.valueOf(status));
            cases.add(c);
        }
        Map<String, String> empty = new LinkedHashMap<>();
        empty.put("case", "TESTCASE: Validar " + action + " con campos vacíos");
        for (String f : fields) empty.put(f, "''");
        empty.put("expectedStatus", String.valueOf(status));
        cases.add(empty);

        Map<String, String> nullAll = new LinkedHashMap<>();
        nullAll.put("case", "TESTCASE: Validar " + action + " con campos nulos");
        for (String f : fields) nullAll.put(f, "null");
        nullAll.put("expectedStatus", String.valueOf(status));
        cases.add(nullAll);

        for (int i = 0; i < cases.size(); i++) {
            sb.append("  {\n");
            List<Map.Entry<String, String>> entries = new ArrayList<>(cases.get(i).entrySet());
            for (int j = 0; j < entries.size(); j++) {
                String k = entries.get(j).getKey();
                String v = entries.get(j).getValue();
                if (k.equals("expectedStatus")) {
                    sb.append("    \"").append(k).append("\": ").append(v);
                } else {
                    sb.append("    \"").append(k).append("\": \"").append(v).append("\"");
                }
                if (j < entries.size() - 1) sb.append(",");
                sb.append("\n");
            }
            sb.append("  }");
            if (i < cases.size() - 1) sb.append(",");
            sb.append("\n");
        }
        sb.append("]\n");

        String path = BASE + "/" + folder + "/structure/data/" + action + entity + "s/" + action + entity + ".json";
        write(path, sb.toString());
    }

    @SuppressWarnings("unchecked")
    static void genFunctionalFeaturePost(Map<String, Object> ctx) throws IOException {
        String folder = (String) ctx.get("folderName");
        String action = (String) ctx.get("action");
        String entity = (String) ctx.get("entity");
        List<String> fields = (List<String>) ctx.get("bodyFields");
        Map<String, String> headers = (Map<String, String>) ctx.get("headers");
        String method = (String) ctx.get("method");

        StringBuilder setLines = new StringBuilder();
        StringBuilder matchLines = new StringBuilder();
        for (String f : fields) {
            setLines.append("    * set ").append(action).append(entity).append("Body.").append(f)
                    .append(" = <").append(f).append(">\n");
            matchLines.append("    And match response.").append(f).append(" == <").append(f).append(">\n");
        }

        String content = "@" + folder + "Services\n"
            + "Feature: Test API " + action + " " + entity + "\n\n"
            + "  Background:\n"
            + "    * url url" + pascal(folder) + "\n"
            + "    And def " + action + entity + "Body = read('classpath:integration/features/" + folder + "/functional/request/" + action + entity + "Body.json')\n\n"
            + "  Scenario Outline: " + pascal(action) + " new " + entity.toLowerCase() + " _ <case>\n"
            + "    Given path '" + folder + "'\n"
            + headerLines(headers, "    ") + "\n"
            + setLines
            + "    And request " + action + entity + "Body\n"
            + "    When method " + method + "\n"
            + "    Then status <expectedStatus>\n"
            + matchLines
            + "\n    Examples:\n"
            + "      | read('classpath:integration/features/" + folder + "/functional/data/" + action + entity + "s/" + action + entity + ".json') |\n";

        write(BASE + "/" + folder + "/functional/feature/" + action + entity + "s.feature", content);
    }

    @SuppressWarnings("unchecked")
    static void genStructureFeaturePost(Map<String, Object> ctx) throws IOException {
        String folder = (String) ctx.get("folderName");
        String action = (String) ctx.get("action");
        String entity = (String) ctx.get("entity");
        List<String> fields = (List<String>) ctx.get("bodyFields");
        Map<String, String> headers = (Map<String, String>) ctx.get("headers");
        String method = (String) ctx.get("method");

        StringBuilder setLines = new StringBuilder();
        for (String f : fields) {
            setLines.append("    * set ").append(action).append(entity).append("Body.").append(f)
                    .append(" = <").append(f).append(">\n");
        }

        String content = "@" + folder + "Services\n"
            + "Feature: Test Structure " + action + " " + entity + "\n\n"
            + "  Background:\n"
            + "    * url url" + pascal(folder) + "\n"
            + "    And def " + action + entity + "Body = read('classpath:integration/features/" + folder + "/functional/request/" + action + entity + "Body.json')\n\n"
            + "  Scenario Outline: " + pascal(action) + " " + entity.toLowerCase() + " structure validation _ <case>\n"
            + "    Given path '" + folder + "'\n"
            + headerLines(headers, "    ") + "\n"
            + setLines
            + "    And request " + action + entity + "Body\n"
            + "    When method " + method + "\n"
            + "    Then status <expectedStatus>\n\n"
            + "    Examples:\n"
            + "      | read('classpath:integration/features/" + folder + "/structure/data/" + action + entity + "s/" + action + entity + ".json') |\n";

        write(BASE + "/" + folder + "/structure/feature/" + action + entity + "s.feature", content);
    }

    @SuppressWarnings("unchecked")
    static void genPerformanceCsvPost(Map<String, Object> ctx) throws IOException {
        String folder = (String) ctx.get("folderName");
        String action = (String) ctx.get("action");
        String entity = (String) ctx.get("entity");
        List<String> fields = (List<String>) ctx.get("bodyFields");
        Map<String, String> body = (Map<String, String>) ctx.get("body");

        StringBuilder sb = new StringBuilder(String.join(",", fields)).append("\n");
        for (int i = 1; i <= 30; i++) {
            List<String> row = new ArrayList<>();
            for (String f : fields) row.add(body.getOrDefault(f, f) + i);
            sb.append(String.join(",", row)).append("\n");
        }
        write(BASE + "/" + folder + "/performance/data/" + action + entity + "s/" + action + entity + ".csv", sb.toString());
    }

    @SuppressWarnings("unchecked")
    static void genPerformanceFeaturePost(Map<String, Object> ctx) throws IOException {
        String folder = (String) ctx.get("folderName");
        String action = (String) ctx.get("action");
        String entity = (String) ctx.get("entity");
        List<String> fields = (List<String>) ctx.get("bodyFields");
        Map<String, String> headers = (Map<String, String>) ctx.get("headers");
        int status = (int) ctx.get("expectedStatus");
        String method = (String) ctx.get("method");

        StringBuilder gatling = new StringBuilder();
        StringBuilder setLines = new StringBuilder();
        StringBuilder matchLines = new StringBuilder();
        for (int i = 0; i < fields.size(); i++) {
            String f = fields.get(i);
            if (i == 0) {
                gatling.append("    * def ").append(f).append(" = karate.get('__gatling.").append(f).append("','Prueba') + util.getCont()\n");
            } else {
                gatling.append("    * def ").append(f).append(" = karate.get('__gatling.").append(f).append("','Prueba')\n");
            }
            setLines.append("    * set ").append(action).append(entity).append("Body.").append(f).append(" = ").append(f).append("\n");
            matchLines.append("    And match response.").append(f).append(" == ").append(f).append("\n");
        }

        String content = "Feature: Performance Test API " + action + " " + entity + "\n\n"
            + "  Background:\n"
            + "    * url url" + pascal(folder) + "\n"
            + "    And def " + action + entity + "Body = read('classpath:integration/features/" + folder + "/functional/request/" + action + entity + "Body.json')\n"
            + "    * def util = Java.type('integration.Utils')\n\n"
            + "  @performance=" + action + entity + "\n"
            + "  Scenario: Performance " + pascal(action) + " " + entity + "\n"
            + "    Given path '" + folder + "'\n"
            + headerLines(headers, "    ") + "\n"
            + gatling
            + setLines
            + "    And request " + action + entity + "Body\n"
            + "    When method " + method + "\n"
            + "    Then status " + status + "\n"
            + "    * util.guardarDatos( ' ______REQUEST '+ karate.pretty(" + action + entity + "Body) +' _____RESPONSE ' +karate.pretty(response))\n"
            + matchLines;

        write(BASE + "/" + folder + "/performance/feature/" + action + entity + "s.feature", content);
    }

    // -------------------------------------------------------------------------
    // GET generators
    // -------------------------------------------------------------------------
    @SuppressWarnings("unchecked")
    static void genFunctionalDataGet(Map<String, Object> ctx) throws IOException {
        String folder = (String) ctx.get("folderName");
        String action = (String) ctx.get("action");
        String entity = (String) ctx.get("entity");

        String ok = "[\n"
            + "  {\"case\": \"TESTCASE: Validar consulta de " + entity.toLowerCase() + " exitosa\", \"entityId\": 1, \"expectedStatus\": 200},\n"
            + "  {\"case\": \"TESTCASE: Validar que no se presente desbordamiento de variables\", \"entityId\": 10, \"expectedStatus\": 200}\n"
            + "]\n";

        String fail = "[\n"
            + "  {\"case\": \"TESTCASE: Validar que al no encontrar un " + entity.toLowerCase() + " devuelva vacío\", \"entityId\": \"10000\", \"expectedStatus\": 404},\n"
            + "  {\"case\": \"TESTCASE: Validar que al enviar un valor no numérico se maneje la excepción\", \"entityId\": \"'23L'\", \"expectedStatus\": 404},\n"
            + "  {\"case\": \"TESTCASE: Validar que se manejen caracteres especiales\", \"entityId\": \"'1000#'\", \"expectedStatus\": 404}\n"
            + "]\n";

        String base = BASE + "/" + folder + "/functional/data/" + action + entity + "s/";
        write(base + action + entity + ".json", ok);
        write(base + action + entity + "Failed.json", fail);
    }

    @SuppressWarnings("unchecked")
    static void genFunctionalFeatureGet(Map<String, Object> ctx) throws IOException {
        String folder = (String) ctx.get("folderName");
        String action = (String) ctx.get("action");
        String entity = (String) ctx.get("entity");
        Map<String, String> headers = (Map<String, String>) ctx.get("headers");

        String content = "@" + folder + "Services\n"
            + "Feature: Test API Get " + entity + "\n\n"
            + "  Background:\n"
            + "    * url url" + pascal(folder) + "\n\n"
            + "  Scenario Outline: Get " + entity.toLowerCase() + " by ID _ <case>\n"
            + "    Given path '" + folder + "', <entityId>\n"
            + headerLines(headers, "    ") + "\n"
            + "    When method GET\n"
            + "    Then status <expectedStatus>\n"
            + "    And match response.id == <entityId>\n"
            + "    And match response.name != null\n\n"
            + "    Examples:\n"
            + "      | read('classpath:integration/features/" + folder + "/functional/data/" + action + entity + "s/" + action + entity + ".json') |\n\n"
            + "  Scenario Outline: Get " + entity.toLowerCase() + " by ID Failed _ <case>\n"
            + "    Given path '" + folder + "', <entityId>\n"
            + headerLines(headers, "    ") + "\n"
            + "    When method GET\n"
            + "    Then status <expectedStatus>\n"
            + "    And match response.id == '#notpresent'\n"
            + "    And match response.name == '#notpresent'\n\n"
            + "    Examples:\n"
            + "      | read('classpath:integration/features/" + folder + "/functional/data/" + action + entity + "s/" + action + entity + "Failed.json') |\n";

        write(BASE + "/" + folder + "/functional/feature/" + action + entity + "s.feature", content);
    }

    @SuppressWarnings("unchecked")
    static void genStructureDataGet(Map<String, Object> ctx) throws IOException {
        String folder = (String) ctx.get("folderName");
        String action = (String) ctx.get("action");
        String entity = (String) ctx.get("entity");

        String content = "[\n"
            + "  {\"case\": \"TESTCASE: Validar consulta con ID nulo\",         \"entityId\": \"null\", \"expectedStatus\": 404},\n"
            + "  {\"case\": \"TESTCASE: Validar consulta con ID vacío\",         \"entityId\": \"''\",   \"expectedStatus\": 404},\n"
            + "  {\"case\": \"TESTCASE: Validar consulta con ID negativo\",      \"entityId\": \"-1\",   \"expectedStatus\": 404},\n"
            + "  {\"case\": \"TESTCASE: Validar consulta con ID cero\",          \"entityId\": \"0\",    \"expectedStatus\": 404},\n"
            + "  {\"case\": \"TESTCASE: Validar consulta con ID con espacios\",  \"entityId\": \"' '\",  \"expectedStatus\": 404}\n"
            + "]\n";

        write(BASE + "/" + folder + "/structure/data/" + action + entity + "s/" + action + entity + ".json", content);
    }

    @SuppressWarnings("unchecked")
    static void genStructureFeatureGet(Map<String, Object> ctx) throws IOException {
        String folder = (String) ctx.get("folderName");
        String action = (String) ctx.get("action");
        String entity = (String) ctx.get("entity");
        Map<String, String> headers = (Map<String, String>) ctx.get("headers");

        String content = "@" + folder + "Services\n"
            + "Feature: Test Structure Get " + entity + "\n\n"
            + "  Background:\n"
            + "    * url url" + pascal(folder) + "\n\n"
            + "  Scenario Outline: Get " + entity.toLowerCase() + " structure validation _ <case>\n"
            + "    Given path '" + folder + "', <entityId>\n"
            + headerLines(headers, "    ") + "\n"
            + "    When method GET\n"
            + "    Then status <expectedStatus>\n\n"
            + "    Examples:\n"
            + "      | read('classpath:integration/features/" + folder + "/structure/data/" + action + entity + "s/" + action + entity + ".json') |\n";

        write(BASE + "/" + folder + "/structure/feature/" + action + entity + "s.feature", content);
    }

    @SuppressWarnings("unchecked")
    static void genPerformanceCsvGet(Map<String, Object> ctx) throws IOException {
        String folder = (String) ctx.get("folderName");
        String action = (String) ctx.get("action");
        String entity = (String) ctx.get("entity");

        StringBuilder sb = new StringBuilder("userId\n");
        for (int i = 0; i < 30; i++) sb.append((i % 10) + 1).append("\n");
        write(BASE + "/" + folder + "/performance/data/" + action + entity + "s/" + action + entity + ".csv", sb.toString());
    }

    @SuppressWarnings("unchecked")
    static void genPerformanceFeatureGet(Map<String, Object> ctx) throws IOException {
        String folder = (String) ctx.get("folderName");
        String action = (String) ctx.get("action");
        String entity = (String) ctx.get("entity");
        Map<String, String> headers = (Map<String, String>) ctx.get("headers");

        String content = "Feature: Performance Test API Get " + entity + "\n\n"
            + "  Background:\n"
            + "    * url url" + pascal(folder) + "\n"
            + "    * def util = Java.type('integration.Utils')\n\n"
            + "  @performance=" + action + entity + "\n"
            + "  Scenario: Performance Get " + entity + "\n"
            + "    Given path '" + folder + "', __gatling.userId\n"
            + headerLines(headers, "    ") + "\n"
            + "    When method GET\n"
            + "    Then status 200\n"
            + "    * util.guardarDatos( ' ______RESPONSE ' + karate.pretty(response))\n"
            + "    And match response.id != null\n"
            + "    And match response.name != null\n";

        write(BASE + "/" + folder + "/performance/feature/" + action + entity + "s.feature", content);
    }

    // -------------------------------------------------------------------------
    // Simulation (shared)
    // -------------------------------------------------------------------------
    @SuppressWarnings("unchecked")
    static void genSimulation(Map<String, Object> ctx) throws IOException {
        String folder = (String) ctx.get("folderName");
        String action = (String) ctx.get("action");
        String entity = (String) ctx.get("entity");
        String simClass = pascal(action) + entity + "Simulation";

        String content = "package simulations." + folder + "\n\n"
            + "import com.intuit.karate.gatling.PreDef.{karateFeature, karateProtocol}\n"
            + "import io.gatling.core.Predef.{Simulation, configuration, constantUsersPerSec, csv, openInjectionProfileFactory, scenario}\n\n"
            + "import scala.concurrent.duration.DurationInt\n"
            + "import scala.language.postfixOps\n\n"
            + "class " + simClass + " extends Simulation {\n\n"
            + "  val feed = csv(\"integration/features/" + folder + "/performance/data/" + action + entity + "s/" + action + entity + ".csv\").circular\n\n"
            + "  val run" + entity + " = scenario(\"" + pascal(action) + " " + entity + "\")\n"
            + "    .feed(feed)\n"
            + "    .exec(karateFeature(\"classpath:integration/features/" + folder + "/performance/feature/" + action + entity + "s.feature@performance=" + action + entity + "\"))\n\n"
            + "  val protocol = karateProtocol(\n  )\n\n"
            + "  protocol.runner.karateEnv(\"perf\")\n"
            + "  setUp(\n"
            + "    run" + entity + ".inject(\n"
            + "      constantUsersPerSec(3) during (20 seconds),\n"
            + "      constantUsersPerSec(4) during (20 seconds),\n"
            + "      constantUsersPerSec(5) during (20 seconds),\n"
            + "      constantUsersPerSec(6) during (20 seconds)\n"
            + "    ).protocols(protocol)\n"
            + "  ).maxDuration(5.minutes)\n"
            + "}\n";

        write(SIM_BASE + "/" + folder + "/" + simClass + ".scala", content);
    }

    // -------------------------------------------------------------------------
    // Env files update
    // -------------------------------------------------------------------------
    @SuppressWarnings("unchecked")
    static void updateEnvFiles(Map<String, Object> ctx) throws IOException {
        String folder2 = (String) ctx.get("folderName");
        String baseUrl = (String) ctx.get("baseUrl");
        String key     = "url" + pascal(folder2);

        File envDir = new File(ENV_DIR);
        if (!envDir.exists()) return;

        for (File f : Objects.requireNonNull(envDir.listFiles((d, n) -> n.endsWith(".json")))) {
            String content = new String(Files.readAllBytes(f.toPath()), "UTF-8");
            if (content.contains(key)) {
                System.out.println("  [=] " + f.getPath() + " ya tiene " + key);
                continue;
            }
            // Insert after opening brace
            content = content.replaceFirst("\\{", "{\n  \"" + key + "\": \"" + baseUrl + "\",");
            Files.write(f.toPath(), content.getBytes("UTF-8"));
            System.out.println("  [+] " + f.getPath() + " → " + key);
        }
    }
}
