package com.openvuture.palvera.ui.onboarding

import com.openvuture.palvera.data.FirstStartRecord

/** Setup cards in order: welcome, three shaping choices, then one per Android permission. */
enum class SetupStep { Welcome, Theme, Icons, Hand, HomeRole, LiveWallpaper, Contacts, Notifications, Network }

enum class TourStep { CornerButton, SwipeUp, HoldToEdit, Alphabet, Gestures }

/** What is already true on this phone, so a card that would ask for it is left out. */
data class FirstStartFacts(
    val isHomeApp: Boolean,
    val isLiveWallpaperOn: Boolean,
    val hasContactsAccess: Boolean,
    /** Always true below Android 13, where no one asks. */
    val canNotify: Boolean,
    /** On, the alphabet card explains the strip; off, it offers to turn it on. */
    val isAlphabetOn: Boolean,
    val hasCornerButton: Boolean,
    /** False only where the system lets the user take it away (GrapheneOS); without it no update is ever announced. */
    val hasNetwork: Boolean = true,
    /** Off in About: the note after an update has nothing to promise. */
    val isUpdateCheckOn: Boolean = true,
)

sealed interface FirstStartScreen {
    data object None : FirstStartScreen

    /** Asking cards open at setup start, so the "2 of 3" count does not jump. */
    data class Setup(val step: SetupStep, val permissionSteps: List<SetupStep>) : FirstStartScreen

    data class Tour(val step: TourStep) : FirstStartScreen

    data object UpdateNote : FirstStartScreen

    /** Every update note is followed by this ask for support. */
    data object SupportNote : FirstStartScreen

    /** After the update note, for someone past the first start whose phone denies Palvera the network. */
    data object NetworkNote : FirstStartScreen
}

/** Fresh install gets setup; an update from a build without first start gets the update note. */
fun firstScreenOnStart(
    record: FirstStartRecord,
    isFreshInstall: Boolean,
    versionCode: Int,
    facts: FirstStartFacts,
): FirstStartScreen = when {
    // Also a run started again from About: a relaunch in the middle carries on there.
    record.progress != null -> resume(record.progress, facts)
    record.tourDone == null && isFreshInstall -> setupStart(facts)
    record.lastSeenVersion < versionCode -> FirstStartScreen.UpdateNote
    else -> FirstStartScreen.None
}

fun setupStart(facts: FirstStartFacts): FirstStartScreen.Setup =
    FirstStartScreen.Setup(SetupStep.Welcome, SetupStep.entries.filter { it.isAsking() && !it.isDone(facts) })

/** The card after [current], skipping what is already done; null once the setup is through. */
fun nextSetupStep(current: SetupStep, facts: FirstStartFacts): SetupStep? =
    SetupStep.entries.drop(current.ordinal + 1).firstOrNull { !it.isDone(facts) }

/** The card before [current], for a choice card's Back; null on the first card. */
fun previousSetupStep(current: SetupStep, facts: FirstStartFacts): SetupStep? =
    SetupStep.entries.take(current.ordinal).lastOrNull { !it.isDone(facts) }

/** The tour card after [current], or the first one for null; null once the tour is through. */
fun nextTourStep(current: TourStep?, facts: FirstStartFacts): TourStep? =
    TourStep.entries.drop(current?.let { it.ordinal + 1 } ?: 0).firstOrNull { !it.isSkipped(facts) }

/** The screen as one line for the store: `setup:<step>:<asked,steps>` or `tour:<step>`. */
fun FirstStartScreen.toProgress(): String? = when (this) {
    is FirstStartScreen.Setup -> "setup:${step.name}:${permissionSteps.joinToString(",") { it.name }}"
    is FirstStartScreen.Tour -> "tour:${step.name}"
    else -> null
}

/** Resumes the saved card, skipping ones Android answered meanwhile; an unknown line restarts. */
fun resume(progress: String, facts: FirstStartFacts): FirstStartScreen {
    val parts = progress.split(":")
    return when (parts.firstOrNull()) {
        "setup" -> {
            val step = SetupStep.entries.firstOrNull { it.name == parts.getOrNull(1) } ?: return setupStart(facts)
            val stored = parts.getOrNull(2).orEmpty().split(",").mapNotNull { name -> SetupStep.entries.firstOrNull { it.name == name } }
            // A line saved by an older build lacks the questions added since; they count as well.
            val asked = (stored + SetupStep.entries.filter { it.isAsking() && it !in stored && !it.isDone(facts) }).sortedBy { it.ordinal }
            val current = if (step.isDone(facts)) nextSetupStep(step, facts) else step
            if (current != null) FirstStartScreen.Setup(current, asked) else nextTourStep(null, facts)?.let(FirstStartScreen::Tour) ?: FirstStartScreen.None
        }
        "tour" -> TourStep.entries.firstOrNull { it.name == parts.getOrNull(1) }?.let(FirstStartScreen::Tour) ?: setupStart(facts)
        else -> setupStart(facts)
    }
}

/** The three cards that pick a setting rather than ask Android for something. */
fun SetupStep.isChoice() = this == SetupStep.Theme || this == SetupStep.Icons || this == SetupStep.Hand

/** Only the cards that ask Android count towards "1 of 3"; a choice is not a question to Android. */
private fun SetupStep.isAsking() =
    this == SetupStep.HomeRole || this == SetupStep.LiveWallpaper || this == SetupStep.Contacts || this == SetupStep.Notifications ||
        this == SetupStep.Network

private fun SetupStep.isDone(facts: FirstStartFacts) = when (this) {
    SetupStep.Welcome, SetupStep.Theme, SetupStep.Icons, SetupStep.Hand -> false // always shown
    SetupStep.HomeRole -> facts.isHomeApp
    SetupStep.LiveWallpaper -> facts.isLiveWallpaperOn
    SetupStep.Contacts -> facts.hasContactsAccess
    SetupStep.Notifications -> facts.canNotify
    SetupStep.Network -> facts.hasNetwork
}

private fun TourStep.isSkipped(facts: FirstStartFacts) = when (this) {
    // A hidden corner button has nothing to point at.
    TourStep.CornerButton -> !facts.hasCornerButton
    else -> false
}
