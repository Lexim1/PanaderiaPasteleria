package com.panaderia.controller.web;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** Panel básico de la plataforma. Sus datos llegan por /superadmin/api (sesión + CSRF). */
@Controller
public class SuperAdminWeb {
    @GetMapping("/superadmin")
    public String panel(Authentication auth, Model model) {
        model.addAttribute("usuario", auth.getName());
        return "superadmin";
    }
}
