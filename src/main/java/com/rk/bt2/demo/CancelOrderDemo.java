package com.rk.bt2.demo;

import com.rk.bt2.service.OrderService;

public class CancelOrderDemo {

    public static void run() {
        OrderService service = new OrderService();
        service.cancelOrder(1L);
    }
}
