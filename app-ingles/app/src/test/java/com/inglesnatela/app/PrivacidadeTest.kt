package com.inglesnatela.app

import android.content.pm.PackageManager
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** O que foi prometido: nada do que está na tela sai do celular. */
@RunWith(RobolectricTestRunner::class)
class PrivacidadeTest {
    private val app = RuntimeEnvironment.getApplication()
    private val tudo = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS or PackageManager.GET_SERVICES or PackageManager.GET_RECEIVERS or PackageManager.MATCH_DISABLED_COMPONENTS)

    @Test fun `o app nao pede internet`() =
        assertEquals(emptyList<String>(), tudo.requestedPermissions.orEmpty().filter { "INTERNET" in it || "NETWORK" in it || "WIFI" in it })

    @Test fun `a parte da biblioteca que manda estatisticas ficou de fora`() =
        assertEquals(emptyList<String>(), (tudo.services.orEmpty().map { it.name } + tudo.receivers.orEmpty().map { it.name }).filter { "datatransport" in it })
}
