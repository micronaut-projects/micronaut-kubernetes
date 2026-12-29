package io.micronaut.docs.operator
//tag::lockprovider[]
import io.micronaut.context.annotation.Replaces
import io.micronaut.kubernetes.client.operator.leaderelection.LockIdentityProvider
import jakarta.inject.Singleton
//end::lockprovider[]
import io.micronaut.context.annotation.Requires

import scala.util.Random

@Requires(property = "spec.name", value = "CustomLockIdentityProviderSpec")
//tag::lockprovider[]

@Singleton
@Replaces(classOf[LockIdentityProvider])
class CustomLockIdentityProvider extends LockIdentityProvider:

  override def getIdentity: String = {
    // ...
    //end::lockprovider[]
    Random.nextInt().toString
    //tag::lockprovider[]
  }
//end::lockprovider[]
