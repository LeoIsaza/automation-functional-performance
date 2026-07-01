@userServices
Feature: Test API Get Users

  Background:
    * url urlUsers

  Scenario Outline: Get user by ID _ <case>
    Given path 'users', <userId>
    And header X-Channel = 'PUBLIC_SITE'
    And header X-Commerce = 'BANCO'
    When method GET
    Then status <expectedStatus>
    And match response.id == <userId>
    And match response.name != null

    Examples:
      | read('classpath:integration/features/users/functional/data/queryUsers/queryUser.json') |

  Scenario Outline: Get user by ID Failed _ <case>
    Given path 'users', <userId>
    And header X-Channel = 'PUBLIC_SITE'
    And header X-Commerce = 'BANCO'
    When method GET
    Then status <expectedStatus>
    And match response.id == '#notpresent'
    And match response.name == '#notpresent'

    Examples:
      | read('classpath:integration/features/users/functional/data/queryUsers/queryUserFailed.json') |
