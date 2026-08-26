@DigitarConsumo @DigitarConsumoAll @DigitarConsumoStructure @DigitarConsumo @DigitarConsumo_DigitarConsumo @Regression
Feature: DigitarConsumo - DigitarConsumo
        Background:
             * def util = Java.type('integration.Utils')
              And json body = call read('classpath:integration/features/DigitarConsumo/structure/request/DigitarConsumo-request.js')
            * def amb = karate.read('classpath:integration/env/env_' + karate.env + '.json')
            Given url amb.pathDigitarConsumo
             * configure charset = null

        @DigitarConsumo_DigitarConsumo_body_empty
        Scenario Outline: <idTestAzure> - DigitarConsumo - EMPTY <testCase>
              And headers <headers>
              And set body.<campo> = ''
              And request body
             When method POST
             Then status <status>
                And match response.type contains "REQUIRED_VALUE"
              And match response.title contains  "El campo "+'<campo>'+ " es requerido"
              And match response.detail contains  "El campo '"+'<campo>'+ "' es obligatorio"
              And match response.status == <status>
        Examples:
                  | read('classpath:integration/features/DigitarConsumo/structure/data/DigitarConsumo/testBodyField.json') |

        @DigitarConsumo_body_null
        Scenario Outline: <idTestAzure> - DigitarConsumo - NULL <testCase>
              And headers <headers>
              And remove body.<campo>
              And request body
             When method POST
             Then status <status>
                And match response.type contains "REQUIRED_VALUE"
              And match response.title contains  "El campo "+'<campo>'+ " es requerido"
              And match response.detail contains  "El campo '"+'<campo>'+ "' es obligatorio"
              And match response.status == <status>
        Examples:
                  | read('classpath:integration/features/DigitarConsumo/structure/data/DigitarConsumo/testBodyField.json') |

        @DigitarConsumo_body_border_line
        Scenario Outline: <idTestAzure> - DigitarConsumo -  <testCase>
              And headers <headers>
              And set body.<campo> = "<valor>"
              And request body
             When method POST
             Then status <status>
              And match response == <response>
                And match response.type contains "REQUIRED_VALUE"
              And match response.detail contains  ('<campo>').replaceAll("_","")
        Examples:
                  | read('classpath:integration/features/DigitarConsumo/structure/data/DigitarConsumo/testBodyBorderLine.json') |

        @DigitarConsumo_body_validacion_extra
        Scenario Outline: <idTestAzure> - DigitarConsumo -  <testCase>
              And headers <headers>
              And set body.<campo> = <valor>
              And request body
             When method POST
             Then status <status>
              And match response == <response>
                And match response.type contains "REQUIRED_VALUE"
              And match response.detail contains  ('<campo>').replaceAll("_","")
        Examples:
                  | read('classpath:integration/features/DigitarConsumo/structure/data/DigitarConsumo/testBodyValidacionesCampos.json') |

