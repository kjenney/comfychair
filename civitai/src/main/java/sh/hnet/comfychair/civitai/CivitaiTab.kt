package sh.hnet.comfychair.civitai

import androidx.navigation.NavController

/**
 * The Civitai tab of the main navigation bar: its route in the nav graph, its label and its icon. Everything
 * Civitai lives in this module, so the app's navigation files carry nothing but the two marked hook blocks that
 * register it (see civitai/README.md) and upstream changes merge around them.
 */
object CivitaiTab {
    /** The route of the Civitai screen in the main navigation graph. */
    const val ROUTE = "civitai"

    /** The tab's label ("Civitai"). */
    val labelRes = R.string.nav_tab_civitai

    /**
     * The tab's icon, shown selected and unselected alike for now; give it an outlined sibling here (and point
     * [MainNavigationBar]'s hook at it) when the screen gets real content.
     */
    val iconRes = R.drawable.ic_civitai
}

/** Show the Civitai screen, as the navigation bar shows the other tabs' screens. */
fun NavController.navigateToCivitai() = navigate(CivitaiTab.ROUTE) { launchSingleTop = true }