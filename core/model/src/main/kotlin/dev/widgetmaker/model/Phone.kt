package dev.widgetmaker.model

import dev.widgetmaker.model.MixKit.Battery
import dev.widgetmaker.model.MixKit.C
import dev.widgetmaker.model.MixKit.L
import dev.widgetmaker.model.MixKit.P
import dev.widgetmaker.model.MixKit.R
import dev.widgetmaker.model.MixKit.ic
import dev.widgetmaker.model.MixKit.lin
import dev.widgetmaker.model.MixKit.r
import dev.widgetmaker.model.MixKit.s
import dev.widgetmaker.model.MixKit.t
import dev.widgetmaker.model.geometry.Frame

/**
 * The Phone set: RAM, storage, the phone's temperature, the Wi-Fi network and the connected
 * Bluetooth device with its battery. Dark cards, one number in front on each.
 */
internal object PhoneSet {
    private const val CARD = 0xF014161BL
    private const val WHITE = 0xFFFFFFFFL
    private const val DIM = 0x99FFFFFFL
    private const val TRACK = 0x22FFFFFFL
    private const val RAM = 0xFF7C9CFFL
    private const val DISK = 0xFF5EE0B5L
    private const val WARM = 0xFFFFA24DL
    private const val BUDS = 0xFFE8E8E8L

    private fun ph(key: String, title: String, cols: Int, rows: Int, build: () -> List<Layer>) =
        MixKit.Design(key, title, cols, rows, setOf(Battery), pack = "Phone", build = build)

    private fun dv(f: DeviceField, unit: TempUnit = TempUnit.Celsius) = TextSegment.Chip(DataRef.Device(f, unit))

    private fun card(w: Float, h: Float) = r(0f, 0f, w, h, s(CARD), 28f, name = "Card")

    private fun ring(x: Float, y: Float, d: Float, f: DeviceField, col: Long, thick: Float = 10f) = Layer.Progress(
        id = newId(), name = "${f.label} ring", frame = Frame(x, y, d, d), source = DataRef.Device(f),
        fill = s(col), track = s(TRACK), style = ProgressStyle.Ring(thickness = thick, roundCaps = true),
    )

    private fun bar(x: Float, y: Float, w: Float, f: DeviceField, col: Long, h: Float = 8f) = Layer.Progress(
        id = newId(), name = "${f.label} bar", frame = Frame(x, y, w, h), source = DataRef.Device(f),
        fill = s(col), track = s(TRACK),
    )

    /** A 2×2 ring with the percent in the middle and used / total under it. */
    private fun meter(label: String, pct: DeviceField, used: DeviceField, total: DeviceField, col: Long) = listOf(
        card(160f, 160f),
        ring(26f, 14f, 108f, pct, col),
        t(40f, 46f, 80f, 32f, 28f, dv(pct), wt = 600, font = "outfit"),
        t(40f, 78f, 80f, 14f, 11f, P(label), wt = 500, col = DIM, font = "outfit"),
        t(10f, 128f, 140f, 20f, 13f, dv(used), P(" / "), dv(total), wt = 500, col = DIM, font = "outfit"),
    )

    val designs = listOf(
        ph("ram", "RAM in use", 2, 2) {
            meter("RAM", DeviceField.RamPercent, DeviceField.RamUsed, DeviceField.RamTotal, RAM)
        },
        ph("storage", "Storage in use", 2, 2) {
            meter("Storage", DeviceField.StoragePercent, DeviceField.StorageUsed, DeviceField.StorageTotal, DISK)
        },
        ph("memory", "RAM and storage", 4, 2) {
            fun row(y: Float, icon: String, label: String, pct: DeviceField, used: DeviceField, total: DeviceField, col: Long) = listOf(
                ic(icon, 22f, y, 22f, 22f, col),
                t(54f, y - 2f, 120f, 26f, 17f, P(label), wt = 600, font = "outfit", al = L),
                t(150f, y - 2f, 148f, 26f, 15f, dv(used), P(" of "), dv(total), wt = 500, col = DIM, font = "outfit", al = R),
                bar(22f, y + 34f, 230f, pct, col),
                t(256f, y + 26f, 44f, 24f, 15f, dv(pct), wt = 600, font = "outfit", al = R),
            )
            listOf(card(320f, 160f)) +
                row(26f, "memory", "RAM", DeviceField.RamPercent, DeviceField.RamUsed, DeviceField.RamTotal, RAM) +
                row(92f, "storage", "Storage", DeviceField.StoragePercent, DeviceField.StorageUsed, DeviceField.StorageTotal, DISK)
        },
        ph("temp", "Phone temperature", 2, 2) {
            listOf(
                card(160f, 160f),
                ic("thermometer", 18f, 18f, 26f, 26f, WARM),
                t(14f, 54f, 132f, 64f, 58f, dv(DeviceField.PhoneTemp), wt = 300, font = "outfit", al = L),
                t(18f, 120f, 128f, 20f, 13f, P("Phone"), wt = 500, col = DIM, font = "outfit", al = L),
            )
        },
        ph("buds", "Earbuds battery", 2, 2) {
            listOf(
                card(160f, 160f),
                ring(34f, 16f, 92f, DeviceField.BtBattery, BUDS, 8f),
                ic("headphones", 64f, 34f, 32f, 32f, WHITE),
                t(40f, 68f, 80f, 26f, 20f, dv(DeviceField.BtBattery), wt = 600, font = "outfit"),
                t(10f, 122f, 140f, 22f, 13f, dv(DeviceField.BtName), wt = 500, col = DIM, font = "outfit"),
            )
        },
        ph("links", "Wi-Fi and Bluetooth", 4, 1) {
            listOf(
                r(0f, 0f, 320f, 80f, s(CARD), 26f, name = "Card"),
                ic("wifi", 20f, 28f, 24f, 24f, WHITE),
                t(52f, 20f, 106f, 40f, 15f, dv(DeviceField.WifiName), wt = 500, font = "outfit", al = L, lines = 2),
                Layer.Shape(id = newId(), name = "Divider", frame = Frame(164f, 22f, 1f, 36f), fill = s(TRACK)),
                ic("bluetooth", 178f, 28f, 24f, 24f, WHITE),
                t(208f, 18f, 98f, 24f, 14f, dv(DeviceField.BtName), wt = 500, font = "outfit", al = L),
                t(208f, 40f, 98f, 22f, 13f, dv(DeviceField.BtBattery), wt = 500, col = DIM, font = "outfit", al = L),
            )
        },
        ph("data", "Data used", 2, 2) {
            fun row(y: Float, icon: String, label: String, used: DeviceField) = listOf(
                ic(icon, 18f, y + 2f, 18f, 18f, DIM),
                t(42f, y, 92f, 22f, 13f, P(label), wt = 500, col = DIM, font = "outfit", al = L),
                // The number's box holds the icon and label, so the row stays one piece when the widget stretches.
                // Narrower than the card on purpose: a box nearly as wide as the widget would stretch like a background.
                t(16f, y, 118f, 62f, 34f, dv(used), wt = 600, font = "outfit", al = Alignment9.BottomStart),
            )
            (listOf(card(160f, 160f)) +
                row(14f, "data", "Mobile", DeviceField.MobileDataUsed) +
                row(84f, "wifi", "Wi-Fi", DeviceField.WifiDataUsed)
            ).map { it.withTapAction(TapAction.DataPlan) }
        },
        ph("data_wide", "Data used, wide", 4, 1) {
            fun half(x: Float, icon: String, label: String, used: DeviceField) = listOf(
                ic(icon, x, 14f, 16f, 16f, DIM),
                t(x + 22f, 11f, 100f, 22f, 13f, P(label), wt = 500, col = DIM, font = "outfit", al = L),
                t(x - 2f, 10f, 136f, 58f, 28f, dv(used), wt = 600, font = "outfit", al = Alignment9.BottomStart),
            )
            (listOf(
                r(0f, 0f, 320f, 80f, s(CARD), 26f, name = "Card"),
                Layer.Shape(id = newId(), name = "Divider", frame = Frame(160f, 18f, 1f, 44f), fill = s(TRACK)),
            ) + half(20f, "data", "Mobile", DeviceField.MobileDataUsed) + half(180f, "wifi", "Wi-Fi", DeviceField.WifiDataUsed))
                .map { it.withTapAction(TapAction.DataPlan) }
        },
        ph("screen_apps", "Screen time and top apps", 3, 3) {
            val ink = 0xFF101213L
            val blue = 0xFF3F7BFFL
            val cyan = 0xFF3EC3E6L
            val green = 0xFF4FDB8EL
            // Stacked rings, all from 12 o'clock: the top three, then the top two, then the first, make one donut.
            fun arc(f: DeviceField, col: Long, track: Long) = Layer.Progress(
                id = newId(), name = "${f.label} arc", frame = Frame(134f, 118f, 94f, 94f), source = DataRef.Device(f),
                fill = s(col), track = s(track), style = ProgressStyle.Ring(thickness = 20f, roundCaps = false),
            )
            fun legend(y: Float, col: Long, name: DeviceField) = listOf(
                r(22f, y + 4f, 6f, 20f, s(col), 2f, name = "Key"),
                t(36f, y, 92f, 28f, 15f, dv(name), wt = 600, col = ink, font = "outfit", al = L, name = name.label),
            )
            listOf(
                r(0f, 0f, 240f, 240f, lin(0xE6EEF3F1, 0xE6C7E08F, 90f), 36f, name = "Card"),
                t(22f, 22f, 196f, 24f, 18f, P("Screen time"), wt = 700, col = 0xFF5D6466L, font = "outfit", al = L),
                t(20f, 46f, 204f, 52f, 42f, TextSegment.Chip(DataRef.ScreenTime), wt = 700, col = ink, font = "outfit", al = L, name = "Screen time"),
                arc(DeviceField.Apps123Share, green, 0xFFA9B3BE),
                arc(DeviceField.Apps12Share, cyan, 0x00000000),
                arc(DeviceField.App1Share, blue, 0x00000000),
            ) + legend(122f, blue, DeviceField.App1Name) + legend(156f, cyan, DeviceField.App2Name) + legend(190f, green, DeviceField.App3Name)
        },
        ph("status", "Phone status", 4, 2) {
            fun cell(x: Float, label: String, pct: DeviceField, col: Long) = listOf(
                ring(x, 18f, 72f, pct, col, 7f),
                t(x + 8f, 40f, 56f, 28f, 17f, dv(pct), wt = 600, font = "outfit"),
                t(x - 6f, 94f, 84f, 16f, 11f, P(label), wt = 500, col = DIM, font = "outfit"),
            )
            listOf(card(320f, 160f)) +
                cell(20f, "RAM", DeviceField.RamPercent, RAM) +
                cell(124f, "Storage", DeviceField.StoragePercent, DISK) +
                listOf(
                    t(222f, 30f, 84f, 48f, 34f, dv(DeviceField.PhoneTemp), wt = 300, font = "outfit", al = C),
                    t(222f, 94f, 84f, 16f, 11f, P("Temp"), wt = 500, col = DIM, font = "outfit"),
                    Layer.Shape(id = newId(), name = "Divider", frame = Frame(20f, 118f, 280f, 1f), fill = s(TRACK)),
                    ic("wifi", 20f, 130f, 16f, 16f, DIM),
                    t(42f, 128f, 110f, 20f, 12f, dv(DeviceField.WifiName), wt = 500, col = DIM, font = "outfit", al = L),
                    ic("headphones", 162f, 130f, 16f, 16f, DIM),
                    t(184f, 128f, 116f, 20f, 12f, dv(DeviceField.BtName), P("  "), dv(DeviceField.BtBattery), wt = 500, col = DIM, font = "outfit", al = L),
                )
        },
    )
}
