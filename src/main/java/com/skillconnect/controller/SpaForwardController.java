package com.skillconnect.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class SpaForwardController {

    @GetMapping({
        "/login",
        "/register",
        "/register-customer",
        "/register-worker",
        "/forgot-password",
        "/reset-password",
        "/workers",
        "/workers/{id}",
        "/api-tester",
        "/customer",
        "/customer/**",
        "/worker",
        "/worker/**",
        "/admin",
        "/admin/**"
    })
    public String forward() {
        return "forward:/index.html";
    }
}
