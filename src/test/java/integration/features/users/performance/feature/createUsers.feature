Feature: Performance Test API create Users

  Background:
    * url urlUsers
    And def createUserBody = read('classpath:integration/features/users/functional/request/createUserBody.json')
    * def util = Java.type('integration.Utils')

  @performance=createUser
  Scenario: Performance Create User
    Given path 'users'
    And header X-Channel = 'PUBLIC_SITE'
    And header X-Commerce = 'BANCO'
    * def name = karate.get('__gatling.name','Prueba')
    * def username = karate.get('__gatling.username','Prueba') + util.getCont()
    * def email = karate.get('__gatling.email','Prueba')
    * set createUserBody.name = name
    * set createUserBody.username = username
    * set createUserBody.email = email
    And request createUserBody
    When method POST
    Then status 201
    * util.guardarDatos( ' ______REQUEST '+ karate.pretty(createUserBody) +' _____RESPONSE ' +karate.pretty(response))
    And match response.name == name
    And match response.username == username
    And match response.email == email
