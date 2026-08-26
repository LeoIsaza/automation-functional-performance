@DigitarConsumo @DigitarConsumoAll @DigitarConsumoStructure @DigitarConsumo @DigitarConsumo_DigitarConsumo @Regression
Feature: DigitarConsumo - DigitarConsumo
        Background:
             * def util = Java.type('integration.Utils')
              And json body = call read('classpath:integration/features/DigitarConsumo/funtional/request/DigitarConsumo-request.js')
            * def amb = karate.read('classpath:integration/env/env_' + karate.env + '.json')
            Given url amb.pathDigitarConsumo
             * configure charset = null

        @DigitarConsumo_funtional_success
        Scenario Outline: <idTestAzure> - DigitarConsumo -  <testCase>
              And headers <headers>
              And request body
             When method POST
             Then status <status>
                And match response.message contains "Operación realizada correctamente"
        Examples:
                  | read('classpath:integration/features/DigitarConsumo/funtional/data/DigitarConsumo/testBodyFuntional.json') |

