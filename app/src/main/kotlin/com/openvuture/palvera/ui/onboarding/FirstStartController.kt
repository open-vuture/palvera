package com.openvuture.palvera.ui.onboarding

import com.openvuture.palvera.data.FirstStartMemory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** In the view model: Android's answers relaunch the activity, and the user must return to their card. */
class FirstStartController(
    private val store: FirstStartMemory,
    private val versionCode: Int,
) {
    private val current = MutableStateFlow<FirstStartScreen>(FirstStartScreen.None)
    val screen: StateFlow<FirstStartScreen> = current.asStateFlow()

    /** Every change goes through here, so the store always holds the card on screen. */
    private fun show(screen: FirstStartScreen) {
        current.value = screen
        store.saveProgress(screen.toProgress())
    }

    private val _isDecided = MutableStateFlow(false)

    /** False until the start screen is chosen: None before that only means "not known yet". */
    val isDecided: StateFlow<Boolean> = _isDecided.asStateFlow()

    /** Ignores repeat taps while open and answers for a card the flow already passed. */
    private var asking: SetupStep? = null

    /** True when the question may go out; false while one is already open. */
    fun startAsking(): Boolean {
        val setup = current.value as? FirstStartScreen.Setup ?: return false
        if (asking != null) return false
        asking = setup.step
        return true
    }

    /** Android answered the question [startAsking] sent, either way. */
    fun onAnswered(facts: FirstStartFacts) {
        val asked = asking
        asking = null
        if ((current.value as? FirstStartScreen.Setup)?.step == asked) nextSetupCard(facts)
    }

    /** Decides once per process what the launcher opens on; later starts keep what is showing. */
    fun onLauncherStarted(isFreshInstall: Boolean, facts: FirstStartFacts) {
        if (_isDecided.value) return
        show(firstScreenOnStart(store.read(), isFreshInstall, versionCode, facts))
        _isDecided.value = true
    }

    /** The current setup card was answered, either way; moves on to the next one or the tour. */
    fun nextSetupCard(facts: FirstStartFacts) {
        val setup = current.value as? FirstStartScreen.Setup ?: return
        val next = nextSetupStep(setup.step, facts)
        show(if (next != null) setup.copy(step = next) else tourOrDone(null, facts))
    }

    /** A choice card's Back: the card before it, as it was left. */
    fun previousSetupCard(facts: FirstStartFacts) {
        val setup = current.value as? FirstStartScreen.Setup ?: return
        previousSetupStep(setup.step, facts)?.let { show(setup.copy(step = it)) }
    }

    fun skipSetup(facts: FirstStartFacts) {
        show(tourOrDone(null, facts))
    }

    fun nextTourCard(facts: FirstStartFacts) {
        val tour = current.value as? FirstStartScreen.Tour ?: return
        show(tourOrDone(tour.step, facts))
    }

    /** Skip tour, Done, or the last card's own action: the first start is over for good. */
    fun finish() {
        store.markTourDone()
        store.markVersionSeen(versionCode)
        show(FirstStartScreen.None)
    }

    /** From Settings, About: the whole first start again; questions already answered stay out. */
    fun startAgain(facts: FirstStartFacts) {
        asking = null
        show(setupStart(facts))
    }

    fun closeUpdateNote() {
        // A late tap on the fading card would bring the support note back.
        if (current.value != FirstStartScreen.UpdateNote) return
        show(FirstStartScreen.SupportNote)
    }

    /** The version counts as seen only here: a process death on the support note shows both notes again. */
    fun closeSupportNote(facts: FirstStartFacts) {
        // A late tap on the fading card would bring the network note back.
        if (current.value != FirstStartScreen.SupportNote) return
        store.markTourDone()
        store.markVersionSeen(versionCode)
        val needsNetwork = !facts.hasNetwork && facts.isUpdateCheckOn
        show(if (needsNetwork) FirstStartScreen.NetworkNote else FirstStartScreen.None)
    }

    fun closeNetworkNote() {
        if (current.value == FirstStartScreen.NetworkNote) show(FirstStartScreen.None)
    }

    private fun tourOrDone(after: TourStep?, facts: FirstStartFacts): FirstStartScreen {
        val next = nextTourStep(after, facts)
        if (next == null) {
            finish()
            return FirstStartScreen.None
        }
        return FirstStartScreen.Tour(next)
    }
}
