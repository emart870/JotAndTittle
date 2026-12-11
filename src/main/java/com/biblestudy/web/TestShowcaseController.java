package com.biblestudy.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * The test showcase (/test-showcase), a page for trying out options side by side before one goes into the app.
 *
 * <p>Empty between rounds; earlier rounds are in git history.
 */
@Controller
public class TestShowcaseController {

    @GetMapping("/test-showcase")
    public String showcase() {
        return "test-showcase";
    }

    /** The page's old address. */
    @GetMapping("/colours")
    public String oldAddress() {
        return "redirect:/test-showcase";
    }
}
