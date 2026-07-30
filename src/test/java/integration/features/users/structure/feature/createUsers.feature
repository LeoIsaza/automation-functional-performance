@usersServices
Feature: Test Structure create User

  Background:
    * url urlUsers
    And def createUserBody = read('classpath:integration/features/users/functional/request/createUserBody.json')

  Scenario Outline: Create user structure validation _ <case>
    Given path 'users'
    And header X-Channel = 'PUBLIC_SITE'
    And header X-Commerce = 'BANCO'
    * set createUserBody.name = <name>
    * set createUserBody.username = <username>
    * set createUserBody.email = <email>
    And request createUserBody
    When method POST
    Then status <expectedStatus>

    Examples:
      | read('classpath:integration/features/users/structure/data/createUsers/createUser.json') |
