package vn.edu.hcmunre.inventory.inventory;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import java.util.function.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hcmunre.inventory.auth.SessionUser;
import vn.edu.hcmunre.inventory.common.ApiException;

@Service
public class IdempotentDocuments {
    public record Result(Map<String,Object> document,boolean replayed) {}
    private final DocumentCreationKeys keys;
    private final InventoryLock locks;
    private final StockSupport support;
    private final ObjectMapper json;
    public IdempotentDocuments(DocumentCreationKeys keys,InventoryLock locks,StockSupport support,ObjectMapper json) {
        this.keys=keys;this.locks=locks;this.support=support;this.json=json;
    }
    @Transactional
    public Result create(DocumentRepository.Kind kind,SessionUser user,String warehouseId,String key,Object input,
            Supplier<Map<String,Object>> create,LongFunction<Map<String,Object>> read) {
        locks.stockGate();var current=support.access(user,StockSupport.identifier(warehouseId));
        if(key==null||!key.matches("[A-Za-z0-9._:-]{16,128}")) throw ApiException.invalid("POST tạo phiếu cần Idempotency-Key từ 16 đến 128 ký tự chữ, số hoặc . _ : -.");
        byte[] keyHash=hash(key.getBytes(StandardCharsets.UTF_8)),fingerprint;
        try { fingerprint=hash(json.writeValueAsBytes(input)); }
        catch(JsonProcessingException ex) { throw new IllegalStateException("Cannot fingerprint document DTO.",ex); }
        locks.creation(current.id(),kind,HexFormat.of().formatHex(keyHash));
        var existing=keys.find(current.id(),kind,keyHash);
        if(existing!=null) {
            if(!MessageDigest.isEqual(existing.requestHash(),fingerprint)) throw StockSupport.conflict("IDEMPOTENCY_CONFLICT","Khóa tạo phiếu đã được dùng với nội dung khác. Tải lại phiếu hoặc tạo một phiếu mới.");
            // Reauthorize and render current permissions; never replay cached financial fields.
            return new Result(read.apply(existing.documentId()),true);
        }
        var document=create.get();
        keys.insert(current.id(),kind,keyHash,fingerprint,StockSupport.identifier(document.get("id").toString()));
        return new Result(document,false);
    }
    private static byte[] hash(byte[] bytes) {
        try { return MessageDigest.getInstance("SHA-256").digest(bytes); }
        catch(NoSuchAlgorithmException ex) { throw new IllegalStateException("SHA-256 is required.",ex); }
    }
}
