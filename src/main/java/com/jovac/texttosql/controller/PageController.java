package com.jovac.texttosql.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class PageController {

    @GetMapping({"/schema", "/health"})
    public String workspacePage() {
        return "forward:/index.html";
    }
}
