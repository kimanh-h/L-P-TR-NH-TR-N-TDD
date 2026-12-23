package com.example.cookbookai

import java.text.Normalizer

/**
 * Goi y bien tau OFFLINE tu nguyen lieu nguoi dung nhap.
 * Day KHONG PHAI cong thuc da duoc luu trong kho mon; khong mo man hinh chi tiet.
 */
object GoiYMonBienTau {
    data class GoiY(
        val tenMon: String,
        val giaiThich: String,
        val cachNau: String,
        val luuY: String
    )

    private fun chuan(text: String): String = Normalizer.normalize(
        text.lowercase().replace('đ', 'd'), Normalizer.Form.NFD
    ).replace(Regex("\\p{M}+"), "")
        .replace(Regex("[^a-z0-9 ]"), " ")
        .replace(Regex("\\s+"), " ").trim()

    private fun co(text: String, cum: String): Boolean =
        Regex("(^| )${Regex.escape(cum)}($| )").containsMatchIn(text)

    fun tuNguyenLieu(input: String): GoiY? {
        val ds = input.split(',', ';', '\n').map(::chuan).filter { it.isNotBlank() }
        if (ds.isEmpty()) return null
        val all = ds.joinToString(" ")
        val bo = ds.any { co(it, "bo") && !co(it, "bo rau") && !co(it, "bo sung") } ||
            ds.any { co(it, "thit bo") }
        val ga = ds.any { co(it, "ga") || co(it, "thit ga") }
        val heo = ds.any { co(it, "thit heo") || co(it, "suon") || co(it, "thit lon") }
        val tom = ds.any { co(it, "tom") }
        val ca = ds.any { co(it, "ca") && !co(it, "ca rot") && !co(it, "ca chua") } ||
            ds.any { co(it, "ca ngu") || co(it, "ca thu") || co(it, "ca loc") }
        val cu = listOf("ca rot", "cu cai", "khoai lang", "khoai tay").any { co(all, it) }
        val chua = listOf("ca chua", "thom", "dua thom", "dua", "me").any { co(all, it) }

        return when {
            bo && cu -> GoiY(
                "Bò hầm củ quả",
                "Ưu tiên thịt bò làm nguyên liệu chính; cà rốt, củ cải và khoai lang có thể tận dụng trong cùng món hầm.",
                "1. Rửa sạch, cắt thịt bò vừa ăn. Gọt vỏ và cắt cà rốt, củ cải, khoai lang thành miếng.\n" +
                    "2. Xào sơ thịt với một ít dầu, hành hoặc tỏi nếu có.\n" +
                    "3. Thêm nước và hầm thịt đến khi gần mềm. Cho cà rốt và củ cải vào trước.\n" +
                    "4. Cho khoai lang vào sau để tránh nát; tiếp tục nấu đến khi thịt và rau củ chín hoàn toàn, nêm vừa ăn.",
                "Đây là món biến tấu gợi ý, chưa có trong 36 công thức. Cần thêm nước và gia vị cơ bản."
            )
            bo -> GoiY(
                "Bò xào cùng rau củ đang có",
                "Dùng thịt bò làm nguyên liệu chính; chọn rau củ phù hợp để xào.",
                "1. Thái thịt bò mỏng, sơ chế rau củ.\n2. Với củ cứng, luộc hoặc chần cho gần mềm trước.\n" +
                    "3. Xào bò đến chín, để riêng; xào rau củ rồi cho thịt vào đảo cùng và nêm vừa ăn.",
                "Đây là món biến tấu, không phải công thức đã lưu."
            )
            ca && chua -> GoiY(
                "Canh chua cá với rau củ đang có",
                "Cá là nguyên liệu chính; cà chua và thơm tạo vị chua ngọt.",
                "1. Làm sạch cá và sơ chế rau quả.\n2. Nấu nước canh với cà chua, thơm và gia vị.\n" +
                    "3. Cho cá vào nấu đến khi chín kỹ, thêm rau phù hợp, nêm vừa ăn.",
                "Nếu dùng loại cá khác công thức gốc, cần điều chỉnh thời gian nấu theo độ dày của cá."
            )
            ca -> GoiY(
                "Cá kho với nguyên liệu đang có",
                "Ưu tiên cá làm nguyên liệu chính.",
                "1. Làm sạch cá.\n2. Ướp với nước mắm và gia vị nếu có.\n" +
                    "3. Kho nhỏ lửa với ít nước đến khi cá chín hoàn toàn.",
                "Đây là gợi ý biến tấu, chưa chắc đã khớp một công thức cụ thể trong app."
            )
            ga && cu -> GoiY(
                "Gà hầm rau củ",
                "Tận dụng thịt gà và các loại củ để nấu món hầm.",
                "1. Làm sạch thịt gà và cắt rau củ.\n2. Cho gà vào nồi, thêm nước và đun sôi.\n" +
                    "3. Thêm củ cứng trước, củ dễ mềm sau; nấu tới khi gà chín kỹ và rau củ mềm.",
                "Đây là món biến tấu, không phải công thức đã có trong app."
            )
            ga -> GoiY(
                "Gà áp chảo với nguyên liệu đang có", "Thịt gà là nguyên liệu chính.",
                "1. Sơ chế, ướp gà.\n2. Áp chảo lửa vừa đến khi gà chín kỹ.\n3. Ăn kèm rau củ đã nấu chín.",
                "Đây là gợi ý biến tấu, cần điều chỉnh theo nguyên liệu thực tế."
            )
            heo && cu -> GoiY(
                "Thịt hầm củ quả", "Tận dụng thịt heo và các loại củ đang có.",
                "1. Sơ chế thịt, cắt củ.\n2. Nấu thịt với nước và gia vị cho gần mềm.\n" +
                    "3. Cho rau củ vào theo độ cứng; nấu chín hoàn toàn rồi nêm lại.",
                "Đây là món biến tấu, chưa lưu trong kho công thức."
            )
            tom -> GoiY(
                "Tôm xào rau củ", "Tôm là nguyên liệu chính; có thể kết hợp rau củ đang có.",
                "1. Rửa sạch, bỏ chỉ lưng tôm.\n2. Sơ chế và làm mềm rau củ cứng trước.\n" +
                    "3. Xào rau củ, thêm tôm và đảo đến khi tôm chín hoàn toàn, nêm vừa ăn.",
                "Đây là món biến tấu, không phải công thức đã lưu."
            )
            cu -> GoiY(
                "Canh rau củ", "Có thể tận dụng cà rốt, củ cải, khoai để nấu canh.",
                "1. Gọt, rửa và cắt rau củ.\n2. Đun nước sôi, cho củ cứng vào trước.\n" +
                    "3. Cho củ dễ mềm vào sau, nêm vừa ăn và nấu chín hoàn toàn.",
                "Đây là món gợi ý từ nguyên liệu, không phải công thức đã lưu."
            )
            else -> null
        }
    }
}
