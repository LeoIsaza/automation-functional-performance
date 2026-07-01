package simulations.users

import com.intuit.karate.gatling.PreDef.{karateFeature, karateProtocol}
import io.gatling.core.Predef.{Simulation, configuration, constantUsersPerSec, csv, openInjectionProfileFactory, scenario}

import scala.concurrent.duration.DurationInt
import scala.language.postfixOps

class CreateUsersSimulation extends Simulation {

  val feed = csv("integration/features/users/performance/data/createUsers/createUser.csv").circular

  val putCreateUser = scenario("Create Users")
    .feed(feed)
    .exec(karateFeature("classpath:integration/features/users/performance/feature/createUsers.feature@performance=createUser"))

  val protocol = karateProtocol(
  )

  protocol.runner.karateEnv("perf")
  setUp(
    putCreateUser.inject(
      constantUsersPerSec(3) during (20 seconds),
      constantUsersPerSec(4) during (20 seconds),
      constantUsersPerSec(5) during (20 seconds),
      constantUsersPerSec(6) during (20 seconds)
    ).protocols(protocol)
  ).maxDuration(5.minutes)
}
