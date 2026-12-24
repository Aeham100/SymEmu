// Phones.kt: the phones SymEmu knows, which engine runs each, and what is proven about it. Pure Kotlin (unit-tested).
// A phone's state is what upstream's documents say (docs/device-matrix.md, docs/devices/, docs/eka1-ngage.md,
// models/registry.toml), never a guess: Proof.DESKTOP means "boots to its home screen in qembian on a PC", which is not
// a promise about this app. Raise a phone's Proof only after a boot in the app on a real device.
package com.symemu.android

/** which engine runs the phone */
enum class Core {
    HOSTED,     // no CPU emulation where the device allows it: PhoneService + libsymbian*.so
    SYBORG,     // QEMU, the open-source EKA2 kernel (Syborg board)
    EKA1,       // QEMU, the phone's own EKA1 kernel
}

enum class Proof(private val shortId: Int, private val textId: Int) {
    INCLUDED(R.string.proof_included, R.string.proof_included_text),
    ANDROID(R.string.proof_android, R.string.proof_android_text),
    DESKTOP(R.string.proof_desktop, R.string.proof_desktop_text),
    DRAFT(R.string.proof_draft, R.string.proof_draft_text);
    val short get() = tr(shortId)
    val text get() = tr(textId)
}

/** the list's groups; Symbian's own names are the same in every language */
enum class Group(private val name_: String, private val labelId: Int = 0) {
    INCLUDED("", R.string.proof_included), S60_1("S60 1st Edition"), S60_2("S60 2nd Edition"), S60_3("S60 3rd Edition"), S60_5("S60 5th Edition"),
    SYMBIAN3("Symbian^3, Anna, Belle"), UIQ("Sony Ericsson UIQ"), COMMUNICATORS("", R.string.group_communicators);
    val label get() = if (labelId == 0) name_ else tr(labelId)
}

enum class Touch { NONE, PEN, FINGERS }

/** the on-screen keys: a classic numeric keypad, a computer-style keyboard, or the few front keys of a touch phone */
enum class Pad { NUMERIC, QWERTY, FRONT }

/** a part of the phone that moves: a property of its QEMU machine and what the two actions are called. outerAt: the
 *  value at which the phone's outer display is the one to look at */
data class Switch(val property: String, private val on: Int, private val off: Int, val outerAt: Boolean? = null) {
    val turnOn get() = tr(on)
    val turnOff get() = tr(off)
}

data class PhoneModel(
    val id: String, val name: String, val maker: String, val os: String, val group: Group,
    val core: Core, val width: Int, val height: Int, val proof: Proof,
    val pad: Pad = Pad.NUMERIC, val touch: Touch = Touch.NONE,
    val gl: Boolean = false,                 // the phone draws its screen on the GPU (Symbian^3 and later)
    private val noteId: Int = 0,
) {
    val note get() = if (noteId == 0) "" else tr(noteId)

    /** the Firmware Builder can make its package (the later phones need a kernel built for them on a PC) */
    val buildable get() = core == Core.EKA1
    /** where its package is made */
    val way get() = tr(if (buildable) R.string.builder else R.string.needs_pc)

    /** QEMU can write the whole machine to a file: the EKA1 boards and the GPU state have no such support yet */
    val saveStates get() = core == Core.SYBORG && !gl
    val switches: List<Switch> get() = when (id) {
        "nokia-9500" -> listOf(Switch("cover-open", R.string.open_lid, R.string.close_lid, outerAt = false))
        "nokia-n90" -> listOf(Switch("fold-closed", R.string.close_fold, R.string.open_fold, outerAt = true), Switch("twisted", R.string.twist, R.string.twist_back))
        "nokia-7650" -> listOf(Switch("slide-closed", R.string.close_slide, R.string.open_slide))
        "nokia-6680", "nokia-n70", "nokia-n72" -> listOf(Switch("slide-closed", R.string.close_lens, R.string.open_lens))
        "se-p800", "se-p900", "se-p910i" -> listOf(Switch("flip-closed", R.string.close_flip, R.string.open_flip))
        else -> emptyList()
    }
    val needsFirmware get() = proof != Proof.INCLUDED
    val sound get() = core == Core.SYBORG && id != Phones.OPEN
}

object Phones {
    const val OPEN = "open-symbian"
    const val N808 = "nokia-808-rm807"

    private val S1 = Group.S60_1
    private val S2 = Group.S60_2
    private val S3 = Group.S60_3
    private val S5 = Group.S60_5
    private val S4 = Group.SYMBIAN3
    private val SE = Group.UIQ
    private val CO = Group.COMMUNICATORS

    private fun eka1(id: String, name: String, os: String, group: Group, proof: Proof, w: Int = 176, h: Int = 208,
                     maker: String = "Nokia", touch: Touch = Touch.NONE, pad: Pad = Pad.NUMERIC, note: Int = 0) =
        PhoneModel(id, name, maker, os, group, Core.EKA1, w, h, proof, pad, touch, noteId = note)

    private fun eka2(id: String, name: String, os: String, group: Group, proof: Proof, w: Int = 240, h: Int = 320,
                     maker: String = "Nokia", touch: Touch = Touch.NONE, pad: Pad = Pad.NUMERIC, gl: Boolean = false, note: Int = 0) =
        PhoneModel(id, name, maker, os, group, Core.SYBORG, w, h, proof, pad, touch, gl, note)

    val all: List<PhoneModel> = listOf(
        PhoneModel(OPEN, "Open Symbian", "Symbian Foundation", "Symbian Foundation", Group.INCLUDED, Core.SYBORG,
            360, 480, Proof.INCLUDED, Pad.QWERTY,
            noteId = R.string.note_open),

        eka1("nokia-7650", "Nokia 7650", "Symbian 6.1", S1, Proof.DESKTOP),
        eka1("ngageqd", "Nokia N-Gage QD", "Symbian 6.1", S1, Proof.DESKTOP),
        eka1("ngage", "Nokia N-Gage", "Symbian 6.1", S1, Proof.DESKTOP),
        eka1("nokia-3650", "Nokia 3650", "Symbian 6.1", S1, Proof.DESKTOP),
        eka1("nokia-3660", "Nokia 3660", "Symbian 6.1", S1, Proof.DESKTOP),

        eka1("nokia-6600", "Nokia 6600", "Symbian 7.0s", S2, Proof.DESKTOP),
        eka1("nokia-3230", "Nokia 3230", "Symbian 7.0s", S2, Proof.DESKTOP),
        eka1("nokia-6260", "Nokia 6260", "Symbian 7.0s", S2, Proof.DESKTOP),
        eka1("nokia-6670", "Nokia 6670", "Symbian 7.0s", S2, Proof.DESKTOP),
        eka1("nokia-7610", "Nokia 7610", "Symbian 7.0s", S2, Proof.DESKTOP),
        eka1("nokia-6630", "Nokia 6630", "Symbian 8.0a", S2, Proof.DESKTOP),
        eka1("nokia-6680", "Nokia 6680", "Symbian 8.0a", S2, Proof.DESKTOP),
        eka1("nokia-n70", "Nokia N70", "Symbian 8.1a", S2, Proof.DESKTOP),
        eka1("nokia-n72", "Nokia N72", "Symbian 8.1a", S2, Proof.DESKTOP),
        eka1("nokia-n90", "Nokia N90", "Symbian 8.1a", S2, Proof.DESKTOP, 352, 416),

        eka2("nokia-n73-rm132", "Nokia N73", "Symbian 9.1", S3, Proof.DESKTOP),
        eka2("nokia-n73-rm133", "Nokia N73 Music Edition", "Symbian 9.1", S3, Proof.DESKTOP),
        eka2("nokia-e61-rm89", "Nokia E61", "Symbian 9.1", S3, Proof.DESKTOP, 320, 240, pad = Pad.QWERTY),
        eka2("nokia-n95-8gb-rm320", "Nokia N95 8GB", "Symbian 9.2", S3, Proof.DESKTOP),
        eka2("nokia-n95-rm159", "Nokia N95", "Symbian 9.2", S3, Proof.DRAFT, note = R.string.note_wizard),
        eka2("nokia-e90-ra6", "Nokia E90 Communicator", "Symbian 9.2", S3, Proof.DESKTOP, 800, 352, pad = Pad.QWERTY),
        eka2("nokia-5730-rm465", "Nokia 5730 XpressMusic", "Symbian 9.3", S3, Proof.DESKTOP),
        eka2("nokia-n79-rm348", "Nokia N79", "Symbian 9.3", S3, Proof.DESKTOP),
        eka2("nokia-6720-rm424", "Nokia 6720 classic", "Symbian 9.3", S3, Proof.DESKTOP),
        eka2("nokia-n86-rm484", "Nokia N86 8MP", "Symbian 9.3", S3, Proof.DRAFT, note = R.string.note_wizard),
        eka2("nokia-e52-rm469", "Nokia E52", "Symbian 9.3", S3, Proof.DRAFT, note = R.string.note_wizard),
        eka2("nokia-e72-rm530", "Nokia E72", "Symbian 9.3", S3, Proof.DRAFT, 320, 240, note = R.string.note_wizard),

        eka2("nokia-e71-rm346", "Nokia E71", "Symbian 9.2", S3, Proof.DRAFT, 320, 240, note = R.string.note_no_start),
        eka2("nokia-n81-8gb-rm179", "Nokia N81 8GB", "Symbian 9.2", S3, Proof.DRAFT, note = R.string.note_no_start),
        eka2("nokia-e5-00-rm632", "Nokia E5-00", "Symbian 9.3", S3, Proof.DRAFT, 320, 240, note = R.string.note_wizard),
        eka2("nokia-n95-8gb-rm321", "Nokia N95 8GB (China)", "Symbian 9.2", S3, Proof.DRAFT, note = R.string.note_never),

        eka2("nokia-5800-rm356", "Nokia 5800 XpressMusic", "Symbian 9.4", S5, Proof.DESKTOP, 360, 640, touch = Touch.PEN, pad = Pad.FRONT),
        eka2("nokia-c6-00-rm612", "Nokia C6-00", "Symbian 9.4", S5, Proof.DESKTOP, 360, 640, touch = Touch.PEN, pad = Pad.FRONT),
        eka2("nokia-5230-rm588", "Nokia 5230", "Symbian 9.4", S5, Proof.DRAFT, 360, 640, touch = Touch.PEN, pad = Pad.FRONT, note = R.string.note_region),
        eka2("nokia-n97-rm505", "Nokia N97", "Symbian 9.4", S5, Proof.DRAFT, 360, 640, touch = Touch.PEN, pad = Pad.FRONT, note = R.string.note_wizard),

        eka2("nokia-n8-rm596", "Nokia N8", "Symbian^3, Anna, Belle", S4, Proof.DESKTOP, 360, 640, touch = Touch.FINGERS, pad = Pad.FRONT, gl = true),
        eka2("nokia-e6-00-rm609", "Nokia E6-00", "Belle Refresh", S4, Proof.DESKTOP, 640, 480, touch = Touch.FINGERS, pad = Pad.QWERTY, gl = true),
        eka2("nokia-701-rm774", "Nokia 701", "Belle FP2", S4, Proof.DESKTOP, 360, 640, touch = Touch.FINGERS, pad = Pad.FRONT, gl = true),
        PhoneModel(N808, "Nokia 808 PureView", "Nokia", "Belle FP2", S4, Core.HOSTED, 360, 640, Proof.ANDROID, Pad.FRONT, Touch.FINGERS, gl = true,
            noteId = R.string.note_808),

        eka1("se-p800", "Sony Ericsson P800", "Symbian 7.0, UIQ 2.0", SE, Proof.DESKTOP, 208, 320, "Sony Ericsson", Touch.PEN),
        eka1("se-p900", "Sony Ericsson P900", "Symbian 7.0, UIQ 2.1", SE, Proof.DESKTOP, 208, 320, "Sony Ericsson", Touch.PEN),
        eka1("se-p910i", "Sony Ericsson P910i", "Symbian 7.0, UIQ 2.1", SE, Proof.DESKTOP, 208, 320, "Sony Ericsson", Touch.PEN),
        eka2("se-p990i", "Sony Ericsson P990i", "Symbian 9.1, UIQ 3.0", SE, Proof.DESKTOP, maker = "Sony Ericsson", touch = Touch.PEN),
        eka2("se-p1i", "Sony Ericsson P1i", "Symbian 9.1, UIQ 3.0", SE, Proof.DESKTOP, maker = "Sony Ericsson", touch = Touch.PEN),

        eka1("nokia-9210", "Nokia 9210 Communicator", "Symbian 6.0, Series 80", CO, Proof.DESKTOP, 640, 200, pad = Pad.QWERTY),
        eka1("nokia-9210i", "Nokia 9210i Communicator", "Symbian 6.0, Series 80", CO, Proof.DESKTOP, 640, 200, pad = Pad.QWERTY),
        eka1("nokia-9500", "Nokia 9500 Communicator", "Symbian 7.0s, Series 80", CO, Proof.DESKTOP, 640, 200, pad = Pad.QWERTY,
            note = R.string.note_lid),
        eka1("nokia-7710", "Nokia 7710", "Symbian 7.0s, Series 90", CO, Proof.DESKTOP, 640, 320, touch = Touch.PEN, pad = Pad.FRONT),
    )

    /** the home screen shows these when they are not on this device yet; all the others are in My Devices */
    val SHOWN = listOf("nokia-3650", "nokia-3660", "nokia-n95-8gb-rm320", "nokia-5800-rm356", "nokia-c6-00-rm612", "nokia-5230-rm588", "nokia-n97-rm505",
        "nokia-n8-rm596", "nokia-e6-00-rm609", "nokia-701-rm774", N808)

    private val byId = all.associateBy { it.id }
    fun find(id: String?): PhoneModel? = byId[id]
    val groups: List<Group> = all.map { it.group }.distinct()
}
