package com.rk.bt2;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import com.rk.bt2.demo.CancelOrderDemo;

@SpringBootApplication
public class Bt2Application {

    public static void main(String[] args) {
        CancelOrderDemo.run();
    }
}
