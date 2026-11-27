package com.healthdekho.ims.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Sends the React app's client-side routes to index.html so a browser refresh on them works. */
@Controller
public class SpaForwardController {

    @GetMapping({"/login", "/dashboard", "/register/{productCode}", "/policies/{policyNumber}"})
    public String forward() {
        return "forward:/index.html";
    }
}
