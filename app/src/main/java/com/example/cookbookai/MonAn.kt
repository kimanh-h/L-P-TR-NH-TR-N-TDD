package com.example.cookbookai

data class BuocNau(val tieuDe: String, val huongDan: String, val soGiay: Int)

data class MonAn(
    val ma: String,
    val ten: String,
    val loai: String,
    val moTa: String,
    val anh: Int,
    val nguyenLieu: List<String>,
    val cacBuoc: List<BuocNau>,
    val anhUrl: String = ""
)

object KhoMonAn {
    private val danhSachMau = listOf(
        MonAn(
            "goi_muc", "Gỏi mực chua cay giòn ngọt", "Món Gỏi",
            "Món khai vị thanh mát với mực, rau củ và nước sốt chua ngọt.", R.drawable.goi_muc,
            listOf("Mực ống tươi: 400 g", "Dưa leo: 1 quả", "Cà rốt: 1 củ nhỏ", "Hành tây: 1/2 củ", "Rau thơm: 1 nắm", "Đậu phộng rang", "Nước mắm: 2 thìa canh", "Chanh, đường, tỏi, ớt"),
            listOf(
                BuocNau("Sơ chế và luộc mực", "Làm sạch mực, cắt miếng vừa ăn. Luộc mực đến khi chín hoàn toàn, vớt ra và để ráo.", 180),
                BuocNau("Chuẩn bị rau củ", "Thái dưa leo, cà rốt và hành tây thành sợi. Rửa sạch rau thơm và để ráo nước.", 240),
                BuocNau("Pha nước sốt", "Trộn nước mắm, nước cốt chanh, đường, tỏi và ớt. Nếm và điều chỉnh cho vừa khẩu vị.", 120),
                BuocNau("Trộn gỏi", "Cho mực chín và rau củ vào tô, rưới sốt rồi trộn đều nhẹ tay.", 120),
                BuocNau("Hoàn thành", "Bày ra đĩa, rắc đậu phộng rang và rau thơm. Thưởng thức ngay.", 60)
            )
        ),
        MonAn(
            "ca_kho", "Cá kho riềng", "Món Kho", "Món cá kho đậm đà hương riềng, ăn cùng cơm nóng.", R.drawable.ca_kho,
            listOf("Cá đã làm sạch: 500 g", "Riềng: 1 củ", "Nước mắm", "Đường và tiêu", "Hành tím", "Nước lọc"),
            listOf(
                BuocNau("Chuẩn bị", "Làm sạch cá, thái riềng và hành tím.", 300),
                BuocNau("Ướp cá", "Ướp cá với riềng, hành, nước mắm và gia vị.", 900),
                BuocNau("Kho cá", "Cho cá vào nồi, thêm nước vừa đủ và kho lửa nhỏ đến khi cá chín, thịt săn chắc.", 1500),
                BuocNau("Hoàn thành", "Nếm lại nước kho và dọn món ăn.", 60)
            )
        ),
        MonAn(
            "tom_chien", "Tôm chiên trứng muối", "Món Chiên", "Tôm giòn hòa cùng sốt trứng muối thơm bùi.", R.drawable.tom_chien,
            listOf("Tôm: 400 g", "Lòng đỏ trứng muối: 3 cái", "Bột chiên giòn", "Dầu ăn", "Bơ và tỏi"),
            listOf(
                BuocNau("Sơ chế tôm", "Làm sạch tôm, để ráo và áo một lớp bột mỏng.", 300),
                BuocNau("Chiên tôm", "Chiên tôm đến khi chín hoàn toàn và lớp vỏ vàng giòn.", 420),
                BuocNau("Làm sốt", "Phi tỏi với bơ, thêm lòng đỏ trứng muối nghiền nhuyễn và đảo đều.", 180),
                BuocNau("Hoàn thành", "Cho tôm vào sốt, đảo đều rồi bày ra đĩa.", 60)
            )
        ),
        MonAn(
            "pizza_chao", "Pizza bằng chảo", "Món Nướng", "Làm pizza tại nhà không cần lò nướng.", R.drawable.pizza_chao,
            listOf("Đế pizza", "Sốt cà chua", "Phô mai", "Xúc xích chín hoặc nguyên liệu đã nấu chín", "Ớt chuông"),
            listOf(
                BuocNau("Chuẩn bị topping", "Thái nhỏ các nguyên liệu và chuẩn bị đế pizza.", 300),
                BuocNau("Xếp nhân", "Phết sốt, thêm phô mai và topping lên đế.", 180),
                BuocNau("Nướng bằng chảo", "Đậy nắp, làm nóng ở lửa nhỏ đến khi đế chín và phô mai tan chảy.", 600),
                BuocNau("Hoàn thành", "Kiểm tra độ chín, cắt miếng và dùng nóng.", 60)
            )
        ),
        MonAn(
            "canh_chua", "Canh chua cá", "Món Canh", "Bát canh chua thanh nhẹ cho bữa cơm gia đình.", R.drawable.canh_chua,
            listOf("Cá: 400 g", "Cà chua", "Dứa", "Đậu bắp", "Me hoặc chanh", "Rau thơm và gia vị"),
            listOf(
                BuocNau("Sơ chế", "Làm sạch cá và rau củ, cắt miếng vừa ăn.", 360),
                BuocNau("Nấu nước canh", "Đun nước với cà chua, dứa và vị chua vừa ăn.", 420),
                BuocNau("Nấu cá", "Cho cá và rau củ vào, đun đến khi cá chín hoàn toàn.", 600),
                BuocNau("Hoàn thành", "Nêm nếm và cho rau thơm trước khi tắt bếp.", 60)
            )
        ),
        MonAn(
            "bo_xao", "Bò xào rau củ", "Món Xào", "Thịt bò mềm kết hợp rau củ nhiều màu sắc.", R.drawable.bo_xao,
            listOf("Thịt bò: 300 g", "Ớt chuông", "Cà rốt", "Hành tây", "Tỏi", "Dầu ăn và gia vị"),
            listOf(
                BuocNau("Chuẩn bị", "Thái thịt bò và các loại rau củ. Ướp thịt với gia vị.", 360),
                BuocNau("Xào rau", "Phi thơm tỏi rồi xào rau củ cho chín vừa.", 300),
                BuocNau("Xào thịt bò", "Thêm thịt bò và đảo đều đến khi thịt chín hoàn toàn.", 300),
                BuocNau("Hoàn thành", "Nêm lại cho vừa ăn rồi bày ra đĩa.", 60)
            )
        )
    ) + MonAnMoRong.danhSach

    // Data Firestore overrides sample recipes by ID; new recipes append to the end.
    val danhSach: List<MonAn>
        get() = MonAnCloud.ghepDanhSach(danhSachMau).filterNot { MonAnCloud.daAn(it.ma) }

    // Admin includes hidden recipes so they can be restored.
    val danhSachQuanTri: List<MonAn>
        get() = MonAnCloud.ghepDanhSach(danhSachMau)

    fun laMonMau(ma: String): Boolean = danhSachMau.any { it.ma == ma }

    fun tim(ma: String?): MonAn? = danhSach.firstOrNull { it.ma == ma }
}
