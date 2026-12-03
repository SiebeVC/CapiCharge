package be.capicharge.browser

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import be.capicharge.ui.theme.CapiSize

/**
 * Sizes of the car screens. [Regular] is the design as drawn (1920 × 720, design px = dp) for
 * wide car screens; [Compact] is for screens shorter than [REGULAR_MIN_HEIGHT] such as the
 * 800 × 400 DHU: smaller parts, same 64 dp minimum touch target (QS-5).
 */
data class CarDimens(
    val compact: Boolean,
    val screenPadding: Dp,
    val sectionGap: Dp,
    val groupGap: Dp,
    // Home
    val headerHeight: Dp,
    val logoTile: Dp,
    val logoImage: Dp,
    val headline: TextUnit,
    val searchBar: Dp,
    val searchText: TextUnit,
    val pinTile: Dp,
    val pinIcon: Dp,
    val pinIconRadius: Dp,
    // Browsing
    val navRail: Dp,
    val railButton: Dp,
    val railIcon: Dp,
    val addressBar: Dp,
    val addressText: TextUnit,
    val addressWidth: Dp,
    /** Kept free at the right of the top row for Android Auto's action button (Reload). */
    val actionCorner: Dp,
    // Tab strip (Browsing) and tab overview (P5.3)
    val tabChipMin: Dp,
    val tabChipMax: Dp,
    val tabChipIcon: Dp,
    val tabCountBox: Dp,
    val overviewHeader: Dp,
    val overviewTitle: TextUnit,
    val overviewGap: Dp,
    val pinChipIcon: Dp,
    val tabCardIcon: Dp,
    val tabCardGap: Dp,
) {
    companion object {
        val REGULAR_MIN_HEIGHT = 600.dp

        val Regular = CarDimens(
            compact = false,
            screenPadding = 24.dp,
            sectionGap = 26.dp,
            groupGap = 14.dp,
            headerHeight = 76.dp,
            logoTile = 56.dp,
            logoImage = 44.dp,
            headline = 58.sp,
            searchBar = CapiSize.searchBar,
            searchText = 26.sp,
            pinTile = 104.dp,
            pinIcon = 60.dp,
            pinIconRadius = 19.dp,
            navRail = CapiSize.navRail,
            railButton = 80.dp,
            railIcon = 32.dp,
            addressBar = CapiSize.control,
            addressText = 21.sp,
            addressWidth = 640.dp,
            actionCorner = 96.dp,
            tabChipMin = 200.dp,
            tabChipMax = 260.dp,
            tabChipIcon = 38.dp,
            tabCountBox = 32.dp,
            overviewHeader = 72.dp,
            overviewTitle = 40.sp,
            overviewGap = 22.dp,
            pinChipIcon = 44.dp,
            tabCardIcon = 48.dp,
            tabCardGap = 20.dp,
        )

        val Compact = CarDimens(
            compact = true,
            screenPadding = 12.dp,
            sectionGap = 12.dp,
            groupGap = 10.dp,
            headerHeight = CapiSize.minTouch,
            logoTile = 48.dp,
            logoImage = 38.dp,
            headline = 30.sp,
            searchBar = CapiSize.control,
            searchText = 21.sp,
            pinTile = CapiSize.control,
            pinIcon = 44.dp,
            pinIconRadius = 14.dp,
            navRail = 88.dp,
            railButton = CapiSize.control,
            railIcon = 28.dp,
            addressBar = CapiSize.minTouch,
            addressText = 18.sp,
            addressWidth = 360.dp,
            actionCorner = 72.dp,
            tabChipMin = 150.dp,
            tabChipMax = 220.dp,
            tabChipIcon = 32.dp,
            tabCountBox = 28.dp,
            overviewHeader = CapiSize.minTouch,
            overviewTitle = 28.sp,
            overviewGap = 12.dp,
            pinChipIcon = 36.dp,
            tabCardIcon = 36.dp,
            tabCardGap = 12.dp,
        )
    }
}
