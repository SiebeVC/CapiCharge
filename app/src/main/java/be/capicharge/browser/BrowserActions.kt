package be.capicharge.browser

import be.capicharge.session.PinnedSite

/** What the car UI can ask for. Implemented by `car.BrowserScreen`, which owns the repositories. */
interface BrowserActions {
    /** The Home button: the home-page setting, or the Home screen when none is set. */
    fun home()

    fun open(site: PinnedSite)

    /** Pin or unpin the page in the address pill. */
    fun togglePin()

    fun unpin(site: PinnedSite)

    /** The Home search bar or the address pill: open the keyboard for the address (P4.2). */
    fun typeAddress()
}
