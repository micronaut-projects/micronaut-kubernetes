package micronaut.client

import io.micronaut.runtime.Micronaut

object Application:

  def main(args: Array[String]): Unit = Micronaut.run(getClass, args*)
