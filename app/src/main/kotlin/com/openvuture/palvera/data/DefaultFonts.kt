package com.openvuture.palvera.data

/** Fresh-install fonts; a setting saved earlier keeps the font it was saved with. */
object DefaultFonts {
    val heading: FontChoice = FontChoice.Builtin(ClockFont.Federo)
    val text: FontChoice = FontChoice.Builtin(ClockFont.Barlow)
    val numbers: FontChoice = FontChoice.Builtin(ClockFont.Federo)
}
