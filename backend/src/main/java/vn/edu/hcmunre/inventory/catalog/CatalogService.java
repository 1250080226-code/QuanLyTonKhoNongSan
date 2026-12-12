package vn.edu.hcmunre.inventory.catalog;

import java.math.BigDecimal;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hcmunre.inventory.auth.*;
import vn.edu.hcmunre.inventory.common.*;
import static vn.edu.hcmunre.inventory.catalog.CatalogModels.*;
import static vn.edu.hcmunre.inventory.catalog.CatalogRepository.Kind;

@Service
@Transactional(readOnly=true)
public class CatalogService {
    private final CatalogRepository catalogs;
    private final WarehouseRepository warehouses;
    private final ProductImages images;
    private final SupplierImages supplierImages;
    private final vn.edu.hcmunre.inventory.inventory.InventoryLock inventoryLock;
    public CatalogService(CatalogRepository catalogs, WarehouseRepository warehouses, ProductImages images, SupplierImages supplierImages, vn.edu.hcmunre.inventory.inventory.InventoryLock inventoryLock) {
        this.catalogs = catalogs; this.warehouses = warehouses; this.images = images; this.supplierImages = supplierImages; this.inventoryLock=inventoryLock;
    }
    public PageResponse<Map<String,Object>> list(Kind kind, SessionUser user, String warehouseId,
            String search, Boolean active, int page, int size) {
        PageResponse.validate(page, size);
        if (page > Integer.MAX_VALUE / size || search.length() > 200) throw ApiException.invalid("Bộ lọc không hợp lệ.");
        Long warehouse = kind == Kind.LOCATIONS ? warehouse(user, warehouseId) : null;
        var result = catalogs.list(kind, warehouse, search.strip(), active, page, size);
        return new PageResponse<>(result.content().stream().map(this::view).toList(), page, size, result.totalElements(), result.totalPages());
    }
    public Map<String,Object> get(Kind kind, long id, SessionUser user) {
        var entry = required(kind, id, false);
        checkScope(entry, user);
        return view(entry);
    }
    public byte[] image(long productId, SessionUser user) {
        var product = (Product)required(Kind.PRODUCTS, productId, false);
        checkScope(product, user);
        if (!product.hasImage) throw ApiException.notFound();
        return images.read(productId);
    }
    public byte[] supplierImage(long supplierId, SessionUser user) {
        var supplier = (Supplier)required(Kind.SUPPLIERS, supplierId, false);
        checkScope(supplier, user);
        if (!supplier.hasImage) throw ApiException.notFound();
        return supplierImages.read(supplierId);
    }
    @Transactional
    public Map<String,Object> save(Kind kind, Long id, CatalogDtos.Write input, SessionUser user) {
        requireEditor(user);
        inventoryLock.catalogWrite();
        String imageDataUrl = switch (input) {
            case CatalogDtos.ProductWrite dto -> dto.imageDataUrl();
            case CatalogDtos.SupplierWrite dto -> dto.imageDataUrl();
            default -> null;
        };
        byte[] image = imageDataUrl == null ? null : imageDataUrl.isEmpty() ? new byte[0] : ProductImages.normalize(imageDataUrl);
        CatalogEntry entry = id == null ? fresh(kind) : required(kind, id, true);
        checkScope(entry, user);
        if (id != null && !entry.version.equals(version(input.expectedVersion()))) {
            throw new ApiException(HttpStatus.CONFLICT, "VERSION_CONFLICT", "Dữ liệu đã thay đổi. Hãy tải lại trước khi sửa.");
        }
        if (entry instanceof NamedEntry named) {
            named.name = text(switch (input) {
                case CatalogDtos.BasicWrite dto -> dto.name();
                case CatalogDtos.UnitWrite dto -> dto.name();
                case CatalogDtos.ProductWrite dto -> dto.name();
                case CatalogDtos.PartnerWrite dto -> dto.name();
                case CatalogDtos.SupplierWrite dto -> dto.name();
                default -> throw ApiException.invalid("Loại danh mục không hợp lệ.");
            });
            named.code = text(input.code()).toUpperCase(Locale.ROOT);
        }
        if (entry instanceof Unit unit && input instanceof CatalogDtos.UnitWrite dto) {
            // Changing precision would silently change the meaning of quantities.
            if (id != null && !unit.decimalPlaces.equals(dto.decimalPlaces()) && catalogs.referencedUnit(id)) inUse();
            unit.decimalPlaces = dto.decimalPlaces();
        } else if (entry instanceof Product product && input instanceof CatalogDtos.ProductWrite dto) {
            long categoryId = identifier(dto.categoryId());
            long unitId = identifier(dto.unitId());
            var category = required(Kind.CATEGORIES, categoryId, true);
            var unit = (Unit)required(Kind.UNITS, unitId, true);
            if (!category.active || !unit.active) throw ApiException.invalid("Nhóm hàng và đơn vị tính phải đang hoạt động.");
            if (id != null && !product.unitId.equals(unitId) && catalogs.hasLots(id)) inUse();
            if (!Set.of("FEFO", "FIFO").contains(dto.issueStrategy())) throw ApiException.invalid("Phương pháp xuất phải là FEFO hoặc FIFO.");
            product.categoryId = categoryId;
            product.unitId = unitId;
            product.issueStrategy = dto.issueStrategy();
            product.safetyStock = quantity(dto.safetyStock(), unit.decimalPlaces);
            product.storageNote = optional(dto.storageNote());
            if(dto.storageTemperatureMin()!=null||dto.storageTemperatureMax()!=null) {
                var minimum=temperature(dto.storageTemperatureMin());var maximum=temperature(dto.storageTemperatureMax());
                if((minimum==null)!=(maximum==null)||(minimum!=null&&minimum.compareTo(maximum)>0))throw ApiException.invalid("Cần đủ nhiệt độ thấp nhất/cao nhất và thấp nhất không vượt cao nhất.");
                product.storageTemperatureMin=minimum;product.storageTemperatureMax=maximum;
            }
            // Missing fields preserve publication data for older internal clients.
            // Publication is explicit and uses the same role, lock and @Version check.
            if (dto.isPublished() != null) product.published = dto.isPublished();
            if (dto.publicDescription() != null) product.publicDescription = optional(dto.publicDescription());
            if (dto.packagingSpecification() != null) product.packagingSpecification = optional(dto.packagingSpecification());
            if (dto.qualityStandard() != null) product.qualityStandard = optional(dto.qualityStandard());
            if (dto.seasonMode() != null) {
                var months = ProductSeasonality.months(dto.seasonMode(), dto.seasonMonths());
                product.seasonMode = dto.seasonMode();
                product.seasonMonths.clear();
                product.seasonMonths.addAll(months);
                if (dto.seasonNote() != null) product.seasonNote = optional(dto.seasonNote());
            } else if (dto.seasonMonths() != null || dto.seasonNote() != null) {
                throw ApiException.invalid("Cần chọn loại lịch mùa vụ khi cập nhật tháng hoặc ghi chú mùa vụ.");
            }
            if (image != null) {
                product.hasImage = image.length > 0;
                product.imageVersion++;
            }
        } else if (entry instanceof Supplier supplier && input instanceof CatalogDtos.SupplierWrite dto) {
            supplier.phone = optional(dto.phone());
            supplier.address = optional(dto.address());
            if (image != null) {
                supplier.hasImage = image.length > 0;
                supplier.imageVersion++;
            }
        } else if (entry instanceof Partner partner && input instanceof CatalogDtos.PartnerWrite dto) {
            partner.phone = optional(dto.phone());
            partner.address = optional(dto.address());
        } else if (entry instanceof StorageLocation location && input instanceof CatalogDtos.LocationWrite dto) {
            long warehouseId = warehouse(user, dto.warehouseId());
            if (id != null && !location.warehouseId.equals(warehouseId)) throw ApiException.invalid("Không thể chuyển vị trí sang kho khác.");
            if (id != null && !dto.isActive() && catalogs.locationHasStock(id)) inUse();
            location.warehouseId = warehouseId;
            location.code = text(dto.code()).toUpperCase(Locale.ROOT);
            location.areaName = text(dto.areaName());
            location.rackName = text(dto.rackName());
            location.tierName = text(dto.tierName());
        }
        entry.active = input.isActive();
        if (id == null) catalogs.insert(entry);
        catalogs.flush(); // Unique constraints and @Version are checked before building the response.
        if (image != null) {
            if (entry instanceof Supplier) supplierImages.save(entry.id, image);
            else images.save(entry.id, image);
        }
        return view(entry);
    }
    private static BigDecimal temperature(String input) {
        if(input==null||input.isBlank())return null;
        if(!input.matches("-?[0-9]{1,2}(\\.[0-9])?"))throw ApiException.invalid("Nhiệt độ cần từ -80 đến 80 °C, tối đa 1 số lẻ.");
        var value=new BigDecimal(input);if(value.compareTo(new BigDecimal("-80"))<0||value.compareTo(new BigDecimal("80"))>0)throw ApiException.invalid("Nhiệt độ cần từ -80 đến 80 °C.");return value;
    }
    private long warehouse(SessionUser user, String input) {
        long id = identifier(input);
        if (!user.canAccess(id)) throw ApiException.forbidden();
        warehouses.findByIdAndActiveTrue(id).orElseThrow(ApiException::notFound);
        return id;
    }
    private void checkScope(CatalogEntry entry, SessionUser user) {
        if (entry instanceof StorageLocation location && location.warehouseId != null && !user.canAccess(location.warehouseId)) throw ApiException.forbidden();
    }
    private CatalogEntry required(Kind kind, long id, boolean lock) {
        var found = catalogs.find(kind, id, lock);
        if (found == null) throw ApiException.notFound();
        return found;
    }
    private CatalogEntry fresh(Kind kind) {
        return switch (kind) {
            case CATEGORIES -> new Category(); case UNITS -> new Unit(); case PRODUCTS -> new Product();
            case SUPPLIERS -> new Supplier(); case CUSTOMERS -> new Customer(); case LOCATIONS -> new StorageLocation();
        };
    }
    private Map<String,Object> view(CatalogEntry entry) {
        Map<String,Object> view = new LinkedHashMap<>();
        view.put("id", entry.id.toString()); view.put("code", entry.code()); view.put("name", entry.name());
        view.put("isActive", entry.active); view.put("version", entry.version.toString());
        if (entry instanceof Unit unit) view.put("decimalPlaces", unit.decimalPlaces);
        if (entry instanceof Product product) {
            view.put("categoryId", product.categoryId.toString()); view.put("unitId", product.unitId.toString());
            view.put("issueStrategy", product.issueStrategy); view.put("safetyStock", product.safetyStock.setScale(3).toPlainString());
            view.put("storageNote", product.storageNote);
            view.put("storageTemperatureMin",product.storageTemperatureMin==null?null:product.storageTemperatureMin.setScale(1).toPlainString());
            view.put("storageTemperatureMax",product.storageTemperatureMax==null?null:product.storageTemperatureMax.setScale(1).toPlainString());
            view.put("hasImage", product.hasImage);
            view.put("imageVersion", product.imageVersion.toString());
            view.put("isPublished", product.published);
            view.put("publicDescription", product.publicDescription);
            view.put("packagingSpecification", product.packagingSpecification);
            view.put("qualityStandard", product.qualityStandard);
            view.put("seasonMode", product.seasonMode);
            view.put("seasonMonths", product.seasonMonths.stream().sorted().toList());
            view.put("seasonNote", product.seasonNote);
        }
        if (entry instanceof Partner partner) { view.put("phone", partner.phone); view.put("address", partner.address); }
        if (entry instanceof Supplier supplier) {
            view.put("hasImage", supplier.hasImage);
            view.put("imageVersion", supplier.imageVersion.toString());
        }
        if (entry instanceof StorageLocation location) {
            view.put("warehouseId", location.warehouseId.toString()); view.put("areaName", location.areaName);
            view.put("rackName", location.rackName); view.put("tierName", location.tierName);
        }
        return view;
    }
    static void requireEditor(SessionUser user) {
        if (!user.isAdmin() && !user.roles().contains(RoleCode.ROLE_WAREHOUSE_MANAGER)) throw ApiException.forbidden();
    }
    private static void inUse() { throw new ApiException(HttpStatus.CONFLICT, "CATALOG_IN_USE", "Dữ liệu đang được sử dụng. Không thể thay đổi thông tin này."); }
    private static String text(String input) {
        if (input == null || input.isBlank()) throw ApiException.invalid("Các trường bắt buộc không được để trống.");
        return input.strip();
    }
    private static String optional(String input) { return input == null || input.isBlank() ? null : input.strip(); }
    public static long identifier(String input) {
        long value = version(input);
        if (value < 1) throw ApiException.invalid("Mã định danh không hợp lệ.");
        return value;
    }
    private static long version(String input) {
        if (input == null || !input.matches("[0-9]{1,19}")) throw ApiException.invalid("Mã định danh hoặc phiên bản không hợp lệ.");
        try { return Long.parseLong(input); }
        catch (NumberFormatException ex) { throw ApiException.invalid("Mã định danh hoặc phiên bản không hợp lệ."); }
    }
    private static BigDecimal quantity(String input, int places) {
        if (input == null || !input.matches("[0-9]{1,16}(\\.[0-9]{1,3})?")) throw ApiException.invalid("Tồn tối thiểu phải là số không âm, tối đa 3 chữ số thập phân.");
        var value = new BigDecimal(input);
        if (value.stripTrailingZeros().scale() > places) throw ApiException.invalid("Tồn tối thiểu vượt độ chính xác của đơn vị tính.");
        return value;
    }
}
