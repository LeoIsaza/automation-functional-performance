@NegativeFile @NegativeFileAll @naturalPersonStructure @naturalPerson @naturalPerson_naturalPerson @Regression
Feature: naturalPerson - naturalPerson
        Background:
             * def util = Java.type('integration.Utils')
              And json body = call read('classpath:integration/features/NegativeFile/funtional/request/naturalPerson-request.js')
            * def amb = karate.read('classpath:integration/env/env_' + karate.env + '.json')
            Given url amb.pathNaturalPerson
             * configure charset = null

        @naturalPerson_funtional_success
        Scenario Outline: <idTestAzure> - naturalPerson -  <testCase>
              And headers <headers>
              And request body
             When method POST
             Then status <status>
                And match response.message contains "Operación realizada correctamente"
        Examples:
                  | read('classpath:integration/features/NegativeFile/funtional/data/naturalPerson/testBodyFuntional.json') |

