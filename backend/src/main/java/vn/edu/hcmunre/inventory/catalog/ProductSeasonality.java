package vn.edu.hcmunre.inventory.catalog;

import java.util.*;
import vn.edu.hcmunre.inventory.common.ApiException;

final class ProductSeasonality {
    private ProductSeasonality() {}
    static SortedSet<Integer> months(String mode, List<Integer> months) {
        if (mode == null || !Set.of("UNSPECIFIED", "YEAR_ROUND", "MONTHLY").contains(mode)) {
            throw ApiException.invalid("Loại lịch mùa vụ không hợp lệ.");
        }
        var result = new TreeSet<Integer>();
        if (months != null) {
            for (Integer month : months) {
                if (month == null || month < 1 || month > 12 || !result.add(month)) {
                    throw ApiException.invalid("Tháng mùa vụ phải từ 1 đến 12 và không trùng nhau.");
                }
            }
        }
        if (mode.equals("MONTHLY") && result.isEmpty()) throw ApiException.invalid("Hãy chọn ít nhất một tháng vào mùa.");
        if (!mode.equals("MONTHLY") && !result.isEmpty()) throw ApiException.invalid("Chỉ lịch theo tháng mới có danh sách tháng vào mùa.");
        return result;
    }
}
