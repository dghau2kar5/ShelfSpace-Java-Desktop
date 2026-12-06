package service;

import java.math.*;
import java.text.Normalizer;
import java.util.*;

public class GiaoHangService {
	public record Tinh(String ten, double viDo, double kinhDo) {
		public String toString() {
			return ten;
		}
	}

	public record UocTinh(String noiGui, String noiNhan, BigDecimal km, BigDecimal phi, int ngay) {
	}

	private static final List<Tinh> TINH = List.of(new Tinh("An Giang", 10.01666667, 105.01666667),
			new Tinh("Bắc Ninh", 21.27305556, 106.19472222), new Tinh("Cà Mau", 9.19222222, 105.13055556),
			new Tinh("Cần Thơ", 10.03250000, 105.78416667), new Tinh("Cao Bằng", 22.66555556, 106.25777778),
			new Tinh("Đà Nẵng", 16.07472222, 108.22388889), new Tinh("Đắk Lắk", 12.67416667, 108.04361111),
			new Tinh("Điện Biên", 21.38527778, 103.01611111), new Tinh("Đồng Nai", 10.95361111, 106.82222222),
			new Tinh("Đồng Tháp", 10.35666667, 106.36472222), new Tinh("Gia Lai", 13.77055556, 109.23250000),
			new Tinh("Hà Nội", 21.00000000, 105.85000000), new Tinh("Hà Tĩnh", 18.34388889, 105.91194444),
			new Tinh("Hải Phòng", 20.86472222, 106.68333333), new Tinh("Hồ Chí Minh", 10.77666667, 106.70083333),
			new Tinh("Huế", 16.46194444, 107.59555556), new Tinh("Hưng Yên", 20.64083333, 106.05694444),
			new Tinh("Khánh Hòa", 12.24500000, 109.19166667), new Tinh("Lai Châu", 22.38611111, 103.47027778),
			new Tinh("Lâm Đồng", 11.95222222, 108.44194444), new Tinh("Lạng Sơn", 21.85277778, 106.76111111),
			new Tinh("Lào Cai", 21.72277778, 104.91138889), new Tinh("Nghệ An", 18.67333333, 105.69222222),
			new Tinh("Ninh Bình", 20.25388889, 105.97500000), new Tinh("Phú Thọ", 21.31222222, 105.39777778),
			new Tinh("Quảng Ngãi", 15.12388889, 108.80166667), new Tinh("Quảng Ninh", 20.95055556, 107.07333333),
			new Tinh("Quảng Trị", 17.44805556, 106.58750000), new Tinh("Sơn La", 21.31138889, 103.91027778),
			new Tinh("Tây Ninh", 10.54277778, 106.40555556), new Tinh("Thái Nguyên", 21.58416667, 105.84111111),
			new Tinh("Thanh Hóa", 19.80722222, 105.79361111), new Tinh("Tuyên Quang", 21.82638889, 105.21388889),
			new Tinh("Vĩnh Long", 10.25694444, 105.94916667));

	public static List<Tinh> danhSach() {
		return TINH;
	}

	private static String chuan(String s) {
		return Normalizer.normalize(Objects.toString(s, "").trim(), Normalizer.Form.NFD).replaceAll("\\p{M}", "")
				.replace('đ', 'd').replace('Đ', 'D').toLowerCase(Locale.ROOT)
				.replaceAll("^(tinh |thanh pho |tp[.]? )", "").trim();
	}

	private static final Map<String, String> CU = Map.ofEntries(Map.entry(chuan("Bắc Giang"), "Bắc Ninh"),
			Map.entry(chuan("Yên Bái"), "Lào Cai"), Map.entry(chuan("Hà Giang"), "Tuyên Quang"),
			Map.entry(chuan("Bắc Kạn"), "Thái Nguyên"), Map.entry(chuan("Vĩnh Phúc"), "Phú Thọ"),
			Map.entry(chuan("Hòa Bình"), "Phú Thọ"), Map.entry(chuan("Hải Dương"), "Hải Phòng"),
			Map.entry(chuan("Thái Bình"), "Hưng Yên"), Map.entry(chuan("Hà Nam"), "Ninh Bình"),
			Map.entry(chuan("Nam Định"), "Ninh Bình"), Map.entry(chuan("Quảng Bình"), "Quảng Trị"),
			Map.entry(chuan("Quảng Nam"), "Đà Nẵng"), Map.entry(chuan("Kon Tum"), "Quảng Ngãi"),
			Map.entry(chuan("Bình Định"), "Gia Lai"), Map.entry(chuan("Phú Yên"), "Đắk Lắk"),
			Map.entry(chuan("Ninh Thuận"), "Khánh Hòa"), Map.entry(chuan("Bình Thuận"), "Lâm Đồng"),
			Map.entry(chuan("Đắk Nông"), "Lâm Đồng"), Map.entry(chuan("Bình Dương"), "Hồ Chí Minh"),
			Map.entry(chuan("Bà Rịa - Vũng Tàu"), "Hồ Chí Minh"), Map.entry(chuan("Bình Phước"), "Đồng Nai"),
			Map.entry(chuan("Long An"), "Tây Ninh"), Map.entry(chuan("Tiền Giang"), "Đồng Tháp"),
			Map.entry(chuan("Bến Tre"), "Vĩnh Long"), Map.entry(chuan("Trà Vinh"), "Vĩnh Long"),
			Map.entry(chuan("Sóc Trăng"), "Cần Thơ"), Map.entry(chuan("Hậu Giang"), "Cần Thơ"),
			Map.entry(chuan("Kiên Giang"), "An Giang"), Map.entry(chuan("Bạc Liêu"), "Cà Mau"),
			Map.entry(chuan("Thừa Thiên Huế"), "Huế"), Map.entry(chuan("TP.HCM"), "Hồ Chí Minh"),
			Map.entry(chuan("HCM"), "Hồ Chí Minh"));

	public static Tinh tim(String name) {
		String key = chuan(name);
		String alias = CU.get(key);
		if (alias != null)
			key = chuan(alias);
		for (Tinh t : TINH)
			if (chuan(t.ten()).equals(key))
				return t;
		throw new IllegalArgumentException("Hãy chọn tỉnh/thành nhận hàng trong danh sách.");
	}

	public static double haversine(double a, double b, double c, double d) {
		double p = Math.toRadians(c - a), q = Math.toRadians(d - b);
		double h = Math.pow(Math.sin(p / 2), 2)
				+ Math.cos(Math.toRadians(a)) * Math.cos(Math.toRadians(c)) * Math.pow(Math.sin(q / 2), 2);
		return 6371 * 2 * Math.asin(Math.sqrt(Math.min(1, Math.max(0, h))));
	}

	public static UocTinh uocTinh(String name) {
		Tinh den = tim(name), tu = tim("Thanh Hóa");
		double km = haversine(tu.viDo(), tu.kinhDo(), den.viDo(), den.kinhDo());
		BigDecimal distance = BigDecimal.valueOf(km).setScale(2, RoundingMode.HALF_UP);
		int fee = km <= 50 ? 20000 : km <= 200 ? 25000 : km <= 500 ? 35000 : km <= 1000 ? 45000 : 55000;
		int days = km <= 50 ? 1 : km <= 200 ? 2 : km <= 500 ? 3 : km <= 1000 ? 4 : 5;
		return new UocTinh("Thanh Hóa, Việt Nam", den.ten(), distance, BigDecimal.valueOf(fee), days);
	}
}
