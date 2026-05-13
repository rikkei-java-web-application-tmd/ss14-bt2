# Phần 1 - Phân Tích Logic Transaction Trong Hibernate

## 1. Bối cảnh nghiệp vụ

Khi một đơn hàng bị huỷ, hệ thống cần:

1. Cập nhật trạng thái đơn hàng thành `"CANCELLED"`
2. Hoàn trả số lượng sản phẩm vào kho (`Product.stock`)

**Quy tắc nghiệp vụ:**

- Nếu đơn hàng không tồn tại:
    - Không được thực hiện bất kỳ thao tác nào
    - Hệ thống phải báo lỗi thân thiện

---

## 2. Đoạn code hiện tại

```java
public void cancelOrder(Long orderId) {

    Session session = HibernateUtils
            .getSessionFactory()
            .openSession();

    try {

        Order order = session.get(Order.class, orderId);

        if (order == null) {
            throw new Exception("Đơn hàng không tồn tại");
        }

        // Bước 1: Huỷ đơn hàng
        order.setStatus("CANCELLED");
        session.update(order);

        // Bước 2: Hoàn kho
        Product product = session.get(
                Product.class,
                order.getProductId()
        );

        product.setStock(
                product.getStock() + order.getQuantity()
        );

        session.update(product);

    } catch (Exception e) {

        System.out.println("Lỗi: " + e.getMessage());

    } finally {
        session.close();
    }
}
```

---

## 3. Trace luồng xử lý

### Bước 1 — Mở Session

```java
Session session = HibernateUtils
        .getSessionFactory()
        .openSession();
```

Hibernate mở kết nối tới database. Tuy nhiên:

- Chưa có Transaction
- Các thao tác đang chạy **độc lập**

### Bước 2 — Kiểm tra Order

```java
Order order = session.get(Order.class, orderId);
```

Hệ thống tìm đơn hàng theo `orderId`. Nếu không tồn tại:

```java
if (order == null)
```

> => Ném Exception, dừng xử lý.

### Bước 3 — Huỷ đơn hàng

```java
order.setStatus("CANCELLED");
session.update(order);
```

Đơn hàng được cập nhật trạng thái sang `"CANCELLED"`. Lúc này:

- Hibernate có thể flush dữ liệu xuống database
- Dữ liệu bắt đầu thay đổi

### Bước 4 — Hoàn kho

```java
Product product = session.get(
        Product.class,
        order.getProductId()
);
```

Hệ thống lấy sản phẩm để cộng lại stock.

**Tình huống lỗi nguy hiểm** — nếu xảy ra bất kỳ trường hợp nào sau:

- `product == null`
- `order.getProductId()` bị sai
- `product.setStock(...)` gây lỗi

Thì exception sẽ xuất hiện giữa chừng, trong khi Order **đã bị đổi sang `"CANCELLED"`**.

**Kết quả dữ liệu:**

| Thành phần | Trạng thái |
|---|---|
| Order | `CANCELLED` |
| Product Stock | ❌ Không được hoàn |

> **=> Dữ liệu sai nghiệp vụ.**

---

## 4. Nguyên nhân gốc rễ

**Nguyên nhân chính: Không sử dụng Transaction**

Code hiện tại:

- Không có `beginTransaction()`
- Không có `commit()`
- Không có `rollback()`

Các thao tác database chạy **rời rạc**, không có cơ chế hoàn tác.

---

## 5. Vi phạm ACID

Hệ thống đã vi phạm tính chất **Atomicity**.

Một transaction phải đảm bảo: hoặc **tất cả thành công**, hoặc **tất cả thất bại**. Nhưng hiện tại:

| Thao tác | Kết quả |
|---|---|
| Huỷ đơn hàng | ✅ Thành công |
| Hoàn kho | ❌ Thất bại |

> **=> Dữ liệu mất đồng bộ.**

---

## 6. Hậu quả thực tế

Nếu lỗi này xảy ra trong production:

- Kho hàng bị thiếu chính xác
- Hệ thống báo đã huỷ đơn nhưng hàng chưa được hoàn kho
- Sai số lượng tồn kho
- Sai báo cáo nhập xuất
- Gây lỗi bán hàng sau này

---

## 7. Giải pháp đúng

Phải sử dụng Hibernate Transaction:

```java
Transaction tx = session.beginTransaction();
```

Sau đó:

- `commit()` — khi toàn bộ nghiệp vụ thành công
- `rollback()` — khi có bất kỳ lỗi nào

---

## 8. Logic đúng sau khi sửa

Luồng xử lý chuẩn:

```
1. Open Session
2. Begin Transaction
3. Kiểm tra Order
4. Huỷ Order
5. Hoàn kho Product
6. Nếu thành công → commit()
   Nếu lỗi        → rollback()
7. Close Session
```

---

## 9. Kết luận

Bài toán này minh hoạ tại sao **Transaction cực kỳ quan trọng** trong các nghiệp vụ nhiều bước.

Nếu không có transaction, dữ liệu rất dễ bị cập nhật một nửa, gây sai lệch nghiệp vụ.

**Giải pháp bắt buộc:**

- Sử dụng `beginTransaction()`
- Kết hợp `commit()` và `rollback()`
- Đảm bảo tính toàn vẹn dữ liệu theo ACID