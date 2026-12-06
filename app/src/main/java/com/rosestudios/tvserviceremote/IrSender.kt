package com.rosestudios.tvserviceremote

import android.content.Context
import android.hardware.ConsumerIrManager

/** One remote key: what we show on screen and the Samsung command byte. */
data class Key(val label: String, val code: Int)

/**
 * Samsung TV IR command bytes (Samsung32 protocol, device address 0x07).
 * Matches the classic LIRC codes, e.g. POWER = 0xE0E040BF.
 */
object SamsungKeys {
    val POWER = Key("Power", 0x02)
    val SOURCE = Key("Source", 0x01)
    val MUTE = Key("Mute", 0x0F)
    val MENU = Key("Menu", 0x1A)
    val INFO = Key("Info", 0x1F)
    val EXIT = Key("Exit", 0x2D)
    val RETURN = Key("Return", 0x58)
    val UP = Key("▲", 0x60)
    val DOWN = Key("▼", 0x61)
    val LEFT = Key("◀", 0x65)
    val RIGHT = Key("▶", 0x62)
    val OK = Key("OK", 0x68)
    val VOL_UP = Key("Vol +", 0x07)
    val VOL_DOWN = Key("Vol −", 0x0B)
    val CH_UP = Key("Ch +", 0x12)
    val CH_DOWN = Key("Ch −", 0x10)
    val K0 = Key("0", 0x11)
    val K1 = Key("1", 0x04)
    val K2 = Key("2", 0x05)
    val K3 = Key("3", 0x06)
    val K4 = Key("4", 0x08)
    val K5 = Key("5", 0x09)
    val K6 = Key("6", 0x0A)
    val K7 = Key("7", 0x0C)
    val K8 = Key("8", 0x0D)
    val K9 = Key("9", 0x0E)
}

class IrSender(context: Context) {

    private val manager: ConsumerIrManager? =
        context.getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager

    val available: Boolean
        get() = try {
            manager?.hasIrEmitter() == true
        } catch (e: Exception) {
            false
        }

    /**
     * Sends one key press the way a real Samsung remote does: the full frame
     * [frames] times, one frame every 108 ms. Blocks while the signal goes out
     * (about 170 ms for 2 frames), so call it off the UI thread.
     */
    fun send(command: Int, frames: Int = 2): Boolean {
        val m = manager ?: return false
        return try {
            if (!m.hasIrEmitter()) return false
            m.transmit(CARRIER_HZ, pattern(ADDRESS, command, frames.coerceIn(1, MAX_FRAMES)))
            true
        } catch (e: Exception) {
            false
        }
    }

    companion object {
        const val CARRIER_HZ = 38000
        const val ADDRESS = 0x07

        /** A real Samsung remote starts a new frame every 108 ms while a key is down. */
        const val FRAME_PERIOD_US = 108_000
        const val MAX_FRAMES = 4

        /**
         * One Samsung32 frame, in microseconds, alternating on/off:
         * 4500 on / 4500 off header, then 32 bits sent LSB first
         * (address, address, command, inverted command), each bit is
         * 560 on followed by 560 off (0) or 1690 off (1), then a 560 stop pulse.
         */
        fun frame(address: Int, command: Int): IntArray {
            val out = ArrayList<Int>(2 + 64 + 1)
            out.add(4500)
            out.add(4500)
            val bytes = intArrayOf(address and 0xFF, address and 0xFF, command and 0xFF, command.inv() and 0xFF)
            for (b in bytes) {
                for (i in 0 until 8) {
                    out.add(560)
                    out.add(if (((b shr i) and 1) == 1) 1690 else 560)
                }
            }
            out.add(560)
            return out.toIntArray()
        }

        /** Length of the silent gap that pads one frame out to the 108 ms period. */
        fun frameGapUs(address: Int, command: Int): Int =
            maxOf(FRAME_PERIOD_US - frame(address, command).sum(), 10_000)

        /** [frames] copies of the frame, each one starting 108 ms after the last. */
        fun pattern(address: Int, command: Int, frames: Int = 1): IntArray {
            val one = frame(address, command)
            val gap = frameGapUs(address, command)
            val out = ArrayList<Int>((one.size + 1) * frames)
            for (n in 0 until frames) {
                if (n > 0) out.add(gap)
                for (v in one) out.add(v)
            }
            return out.toIntArray()
        }
    }
}
