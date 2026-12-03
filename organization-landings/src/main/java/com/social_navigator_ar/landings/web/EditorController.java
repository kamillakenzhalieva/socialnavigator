package com.social_navigator_ar.landings.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class EditorController {
    @GetMapping("/landings/editor")
    public String editor() {
        return "forward:/landings/editor/index.html";
    }
}
