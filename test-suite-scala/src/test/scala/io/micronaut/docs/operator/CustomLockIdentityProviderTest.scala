package io.micronaut.docs.operator

import io.micronaut.context.annotation.Property
import io.micronaut.kubernetes.client.operator.leaderelection.LockIdentityProvider
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Test

@Property(name = "spec.name", value = "CustomLockIdentityProviderSpec")
@MicronautTest(startApplication = false)
class CustomLockIdentityProviderTest @Inject() (lockIdentityProvider: LockIdentityProvider):

  @Test
  def testTheProviderIsReplaced(): Unit =
    assertInstanceOf(classOf[CustomLockIdentityProvider], lockIdentityProvider)
