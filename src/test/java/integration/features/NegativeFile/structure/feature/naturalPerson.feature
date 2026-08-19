@NegativeFile @NegativeFileAll @naturalPersonStructure @naturalPerson @naturalPerson_naturalPerson @Regression
Feature: naturalPerson - naturalPerson
        Background:
             * def util = Java.type('integration.Utils')
              And json body = call read('classpath:integration/features/NegativeFile/structure/request/naturalPerson-request.js')
            * def amb = karate.read('classpath:integration/env/env_' + karate.env + '.json')
            Given url amb.pathNaturalPerson
             * configure charset = null

        @naturalPerson_naturalPerson_body_empty
        Scenario Outline: <idTestAzure> - naturalPerson - EMPTY <testCase>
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
                  | read('classpath:integration/features/NegativeFile/structure/data/naturalPerson/testBodyField.json') |

        @naturalPerson_body_null
        Scenario Outline: <idTestAzure> - naturalPerson - NULL <testCase>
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
                  | read('classpath:integration/features/NegativeFile/structure/data/naturalPerson/testBodyField.json') |

        @naturalPerson_body_border_line
        Scenario Outline: <idTestAzure> - naturalPerson -  <testCase>
              And headers <headers>
              And set body.<campo> = "<valor>"
              And request body
             When method POST
             Then status <status>
              And match response == <response>
                And match response.type contains "REQUIRED_VALUE"
              And match response.detail contains  ('<campo>').replaceAll("_","")
        Examples:
                  | read('classpath:integration/features/NegativeFile/structure/data/naturalPerson/testBodyBorderLine.json') |

        @naturalPerson_body_validacion_extra
        Scenario Outline: <idTestAzure> - naturalPerson -  <testCase>
              And headers <headers>
              And set body.<campo> = <valor>
              And request body
             When method POST
             Then status <status>
              And match response == <response>
                And match response.type contains "REQUIRED_VALUE"
              And match response.detail contains  ('<campo>').replaceAll("_","")
        Examples:
                  | read('classpath:integration/features/NegativeFile/structure/data/naturalPerson/testBodyValidacionesCampos.json') |

