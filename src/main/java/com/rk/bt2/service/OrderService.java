package com.rk.bt2.service;

import com.rk.bt2.config.HibernateUtils;
import com.rk.bt2.entity.Order;
import com.rk.bt2.entity.Product;
import org.hibernate.Session;
import org.hibernate.Transaction;

public class OrderService {

    public void cancelOrder(Long orderId) {

        Session session = HibernateUtils.getSessionFactory().openSession();

        Transaction tx = null;

        try {

            tx = session.beginTransaction();

            Order order = session.get(Order.class, orderId);

            if (order == null) {
                throw new Exception("Order not found!");
            }

            order.setStatus("CANCELLED");

            session.update(order);

            Product product = session.get(Product.class, order.getProductId());

            if (product == null) {
                throw new Exception("Product not found!");
            }

            product.setStock(product.getStock() + order.getQuantity());

            session.update(product);

            tx.commit();

            System.out.println("Cancel order successfully!");

        } catch (Exception e) {

            if (tx != null) {
                tx.rollback();
            }

            System.out.println("Rollback Data: " + e.getMessage()
            );

        } finally {
            session.close();
        }
    }
}