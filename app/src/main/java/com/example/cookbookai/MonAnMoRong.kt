package com.example.cookbookai

// Công thức mẫu bổ sung theo nhóm món từ các frame Figma.
// Có thể thay dữ liệu ở đây bằng API/SQL Server khi triển khai backend.
object MonAnMoRong {
    private fun tao(
        ma: String, ten: String, loai: String, anh: Int, thoiGianPhut: Int,
        nguyenLieu: List<String>, huongDan: List<String>
    ): MonAn {
        val cacBuoc = huongDan.mapIndexed { i, noiDung ->
            BuocNau("Bước ${i + 1}", noiDung,
                (thoiGianPhut * 60 / huongDan.size).coerceAtLeast(60))
        }
        return MonAn(ma, ten, loai, "Công thức tham khảo: $ten.", anh, nguyenLieu, cacBuoc)
    }

    val danhSach = listOf(
        tao(
            "thit_kho_trung", "Thịt kho trứng", "Món Kho", R.drawable.loai_mon_2, 75,
            listOf("Thịt ba chỉ 500 g", "Trứng 4 quả", "Nước mắm, đường", "Hành tím, tiêu", "Nước dừa"),
            listOf("Sơ chế thịt, luộc chín và bóc vỏ trứng.", "Ướp thịt với nước mắm, hành và một ít đường.", "Kho thịt với nước dừa, cho trứng vào và nấu đến khi thịt chín mềm.")
        ),
        tao(
            "ga_kho_gung", "Gà kho gừng", "Món Kho", R.drawable.loai_mon_1, 40,
            listOf("Thịt gà 500 g", "Gừng 1 củ", "Hành tím, tỏi", "Nước mắm, tiêu"),
            listOf("Rửa sạch gà, chặt miếng và thái sợi gừng.", "Ướp gà với gia vị và gừng.", "Kho gà trên lửa vừa với ít nước đến khi thịt chín đều.")
        ),
        tao(
            "ca_bong_kho_tieu", "Cá bống kho tiêu", "Món Kho", R.drawable.loai_mon_22, 45,
            listOf("Cá bống 400 g", "Tiêu xay", "Nước mắm, đường", "Hành tím, ớt"),
            listOf("Làm sạch cá, để ráo nước.", "Ướp cá với nước mắm, hành tím và tiêu.", "Kho lửa nhỏ cho đến khi cá chín và nước kho sánh lại.")
        ),
        tao(
            "ba_chi_kho_tieu", "Thịt ba chỉ kho tiêu", "Món Kho", R.drawable.loai_mon_61, 50,
            listOf("Thịt ba chỉ 500 g", "Tiêu xay", "Hành tím, tỏi", "Nước mắm, đường"),
            listOf("Thái thịt vừa ăn và ướp với hành, tỏi, gia vị.", "Thắng ít đường tạo màu, cho thịt vào đảo.", "Thêm nước và kho đến khi thịt chín mềm, rắc tiêu.")
        ),
        tao(
            "tom_kho_tau", "Tôm kho tàu", "Món Kho", R.drawable.loai_mon_7, 35,
            listOf("Tôm tươi 400 g", "Hành tím, tỏi", "Nước mắm, đường", "Tiêu xay"),
            listOf("Rửa và làm sạch tôm.", "Phi hành tỏi, thêm tôm và gia vị.", "Kho đến khi tôm chín hoàn toàn và sốt áo đều.")
        ),
        tao(
            "goi_ngo_sen", "Gỏi ngó sen tôm thịt", "Món Gỏi", R.drawable.loai_mon_11, 30,
            listOf("Ngó sen 300 g", "Tôm 200 g", "Thịt luộc 150 g", "Cà rốt, rau răm", "Chanh, nước mắm, đường"),
            listOf("Rửa sạch ngó sen, sơ chế cà rốt và rau.", "Luộc chín tôm và thịt, để nguội rồi thái nhỏ.", "Pha nước trộn chua ngọt, trộn nguyên liệu và rắc rau thơm.")
        ),
        tao(
            "goi_ga_xe", "Gỏi gà xé phay", "Món Gỏi", R.drawable.loai_mon_12, 30,
            listOf("Ức gà 350 g", "Hành tây", "Rau răm", "Chanh, nước mắm, đường"),
            listOf("Luộc gà đến khi chín hoàn toàn rồi xé sợi.", "Thái mỏng hành tây, rửa rau răm.", "Trộn gà và rau cùng nước mắm chua ngọt.")
        ),
        tao(
            "goi_xoai_ca_sac", "Gỏi xoài khô cá sặc", "Món Gỏi", R.drawable.loai_mon_18, 20,
            listOf("Xoài xanh 1 quả", "Khô cá sặc 120 g", "Rau thơm", "Chanh, đường, nước mắm"),
            listOf("Nướng hoặc áp chảo cá khô tới khi chín, xé nhỏ.", "Bào sợi xoài xanh và chuẩn bị rau.", "Trộn xoài với cá khô, rau và nước trộn chua ngọt.")
        ),
        tao(
            "goi_du_du", "Gỏi đu đủ tôm khô", "Món Gỏi", R.drawable.loai_mon_26, 20,
            listOf("Đu đủ xanh 300 g", "Tôm khô 100 g", "Cà rốt, rau thơm", "Chanh, nước mắm, đường"),
            listOf("Bào sợi đu đủ và cà rốt, ngâm rửa sạch.", "Ngâm mềm tôm khô, chuẩn bị nước trộn.", "Trộn đều nguyên liệu, nêm chua ngọt vừa ăn.")
        ),
        tao(
            "goi_bo_bop_thau", "Gỏi bò bóp thấu", "Món Gỏi", R.drawable.loai_mon_105, 30,
            listOf("Thịt bò 300 g", "Hành tây, cà rốt", "Rau thơm", "Chanh, nước mắm, đường"),
            listOf("Thái thịt bò mỏng, xào nhanh đến khi chín.", "Sơ chế rau củ và pha nước trộn.", "Trộn thịt bò chín cùng rau củ, nêm vừa ăn.")
        ),
        tao(
            "heo_nuong_satay", "Thịt lợn nướng satay kiểu Thái", "Món Nướng", R.drawable.loai_mon_30, 35,
            listOf("Thịt heo 450 g", "Sả, tỏi", "Nước mắm, đường", "Dầu ăn"),
            listOf("Thái thịt vừa miếng và giã sả tỏi.", "Ướp thịt với gia vị, xiên que nếu muốn.", "Nướng hoặc áp chảo đến khi thịt chín hoàn toàn.")
        ),
        tao(
            "heo_nuong_thai", "Thịt lợn nướng kiểu Thái", "Món Nướng", R.drawable.loai_mon_94, 40,
            listOf("Thịt vai heo 500 g", "Tỏi, tiêu", "Nước mắm", "Mật ong một ít"),
            listOf("Thái thịt, ướp với tỏi và gia vị.", "Làm nóng lò hoặc chảo nướng.", "Nướng đến khi thịt chín đều, cắt lát và dùng nóng.")
        ),
        tao(
            "ga_nuong_mat_ong", "Gà nướng mật ong", "Món Nướng", R.drawable.loai_mon_4, 50,
            listOf("Đùi gà 4 cái", "Mật ong 2 thìa", "Tỏi, nước mắm", "Dầu ăn, tiêu"),
            listOf("Làm sạch gà và để ráo.", "Ướp với mật ong, tỏi và gia vị.", "Nướng đến khi gà chín kỹ và mặt ngoài vàng đều.")
        ),
        tao(
            "suon_nuong_bbq", "Sườn nướng BBQ", "Món Nướng", R.drawable.loai_mon_10, 60,
            listOf("Sườn heo 600 g", "Sốt BBQ", "Tỏi, tiêu", "Mật ong ít"),
            listOf("Sơ chế sườn và ướp với sốt BBQ.", "Bọc sườn và nướng nhiệt vừa tới khi thịt chín.", "Mở giấy bọc, quét thêm sốt, nướng cho bề mặt vàng.")
        ),
        tao(
            "tom_nuong_muoi_ot", "Tôm nướng muối ớt", "Món Nướng", R.drawable.loai_mon_116, 25,
            listOf("Tôm lớn 400 g", "Muối, ớt", "Tỏi, dầu ăn", "Chanh"),
            listOf("Rửa sạch tôm, khía lưng bỏ chỉ đen.", "Trộn muối ớt với tỏi, dầu ăn rồi ướp tôm.", "Nướng đến khi tôm chuyển màu và chín hoàn toàn.")
        ),
        tao(
            "ga_chien_nuoc_mam", "Gà chiên nước mắm", "Món Chiên", R.drawable.loai_mon_52, 35,
            listOf("Cánh gà 500 g", "Nước mắm, đường", "Tỏi, ớt", "Dầu ăn"),
            listOf("Sơ chế gà và thấm khô.", "Chiên gà đến khi chín hoàn toàn và vàng đều.", "Đảo cùng sốt nước mắm tỏi đường cho thấm.")
        ),
        tao(
            "cha_gio_chien", "Chả giò chiên giòn", "Món Chiên", R.drawable.loai_mon_11, 35,
            listOf("Bánh tráng cuốn", "Thịt xay 200 g", "Miến, nấm mèo", "Cà rốt", "Dầu ăn"),
            listOf("Trộn thịt, miến, nấm và cà rốt làm nhân.", "Cuốn nhân trong bánh tráng, gấp kín hai đầu.", "Chiên ngập dầu tới khi nhân chín và vỏ vàng giòn.")
        ),
        tao(
            "ca_chien_gion", "Cá chiên giòn", "Món Chiên", R.drawable.loai_mon_43, 30,
            listOf("Cá nguyên con 500 g", "Muối, tiêu", "Bột chiên giòn", "Dầu ăn"),
            listOf("Làm sạch cá, khứa nhẹ thân và thấm khô.", "Ướp gia vị, áo bột mỏng nếu thích.", "Chiên đến khi cá chín hoàn toàn và da giòn.")
        ),
        tao(
            "khoai_tay_chien", "Khoai tây chiên", "Món Chiên", R.drawable.loai_mon_16, 25,
            listOf("Khoai tây 3 củ", "Dầu ăn", "Muối"),
            listOf("Gọt vỏ và cắt khoai thành thanh đều.", "Rửa và lau khoai thật khô.", "Chiên khoai chín vàng giòn, để ráo rồi rắc muối.")
        ),
        tao(
            "muc_chien_gion", "Mực chiên giòn", "Món Chiên", R.drawable.loai_mon_75, 30,
            listOf("Mực tươi 400 g", "Bột chiên giòn", "Trứng 1 quả", "Dầu ăn"),
            listOf("Làm sạch mực và cắt khoanh.", "Áo mực với trứng và bột chiên.", "Chiên tới khi mực chín và lớp bột vàng giòn.")
        ),
        tao(
            "canh_bi_do", "Canh bí đỏ thịt bằm", "Món Canh", R.drawable.loai_mon_3, 25,
            listOf("Bí đỏ 350 g", "Thịt bằm 150 g", "Hành lá", "Nước mắm, tiêu"),
            listOf("Gọt và cắt bí đỏ thành miếng vừa.", "Xào săn thịt, thêm nước rồi đun sôi.", "Cho bí vào nấu mềm, nêm vừa ăn và thêm hành lá.")
        ),
        tao(
            "canh_kho_qua", "Canh khổ qua nhồi thịt", "Món Canh", R.drawable.loai_mon_25, 45,
            listOf("Khổ qua 3 quả", "Thịt xay 250 g", "Nấm mèo", "Hành, gia vị"),
            listOf("Bổ khổ qua, bỏ ruột và rửa sạch.", "Trộn thịt với nấm, hành rồi nhồi vào khổ qua.", "Ninh trong nước dùng cho tới khi nhân chín hoàn toàn.")
        ),
        tao(
            "canh_rau_ngot", "Canh rau ngót thịt bằm", "Món Canh", R.drawable.loai_mon_44, 20,
            listOf("Rau ngót 250 g", "Thịt bằm 150 g", "Hành tím, gia vị"),
            listOf("Nhặt rau, rửa sạch và vò nhẹ.", "Xào thịt bằm với hành đến khi săn.", "Thêm nước, nấu rau ngót chín mềm rồi nêm vừa ăn.")
        ),
        tao(
            "canh_nam_rau_cu", "Canh nấm rau củ", "Món Canh", R.drawable.loai_mon_41, 25,
            listOf("Nấm tươi 200 g", "Cà rốt 1 củ", "Bắp non", "Hành, gia vị"),
            listOf("Sơ chế nấm, cà rốt và bắp non.", "Đun nước dùng, cho rau củ vào nấu mềm.", "Thêm nấm và nấu chín, nêm nếm trước khi tắt bếp.")
        ),
        tao(
            "canh_cai_thit_bo", "Canh cải thịt bò", "Món Canh", R.drawable.loai_mon_55, 25,
            listOf("Rau cải 250 g", "Thịt bò 180 g", "Gừng", "Gia vị"),
            listOf("Rửa rau cải và thái nhỏ thịt bò.", "Đun nước với ít gừng, cho rau vào trước.", "Cho thịt bò vào đun đến khi chín rồi nêm vừa ăn.")
        ),
        tao(
            "bo_xao_hanh_tay", "Bò xào hành tây", "Món Xào", R.drawable.loai_mon_35, 25,
            listOf("Thịt bò 300 g", "Hành tây 1 củ", "Tỏi, dầu ăn", "Nước mắm, tiêu"),
            listOf("Thái thịt bò và hành tây.", "Phi tỏi, xào thịt bò tới khi vừa chín rồi lấy ra.", "Xào hành mềm, cho bò trở lại và nêm vừa ăn.")
        ),
        tao(
            "rau_muong_xao_toi", "Rau muống xào tỏi", "Món Xào", R.drawable.loai_mon_49, 15,
            listOf("Rau muống 1 bó", "Tỏi 4 tép", "Dầu ăn, gia vị"),
            listOf("Nhặt và rửa sạch rau muống.", "Chần rau nhanh trong nước sôi rồi để ráo.", "Phi tỏi, cho rau vào xào nhanh và nêm vừa ăn.")
        ),
        tao(
            "muc_xao_sa_te", "Mực xào sa tế", "Món Xào", R.drawable.loai_mon_17, 25,
            listOf("Mực 400 g", "Sa tế 1 thìa", "Hành tây, ớt chuông", "Dầu ăn"),
            listOf("Làm sạch mực, cắt khoanh và sơ chế rau củ.", "Xào rau củ với một ít dầu.", "Thêm mực và sa tế, đảo tới khi mực chín hoàn toàn.")
        ),
        tao(
            "mi_xao_hai_san", "Mì xào hải sản", "Món Xào", R.drawable.loai_mon_53, 30,
            listOf("Mì trứng 2 vắt", "Tôm 150 g", "Mực 150 g", "Rau cải, cà rốt", "Tỏi, gia vị"),
            listOf("Trụng mì và sơ chế hải sản, rau củ.", "Xào chín hải sản với tỏi, thêm rau.", "Cho mì vào đảo cùng sốt gia vị đến khi nóng đều.")
        ),
        tao(
            "nam_xao_thap_cam", "Nấm xào thập cẩm", "Món Xào", R.drawable.loai_mon_50, 20,
            listOf("Nấm hỗn hợp 350 g", "Cà rốt", "Ớt chuông", "Tỏi, dầu ăn"),
            listOf("Rửa và cắt nấm cùng rau củ.", "Phi tỏi rồi xào cà rốt, ớt chuông.", "Thêm nấm, xào đến khi chín và nêm vừa ăn.")
        )
    )
}
