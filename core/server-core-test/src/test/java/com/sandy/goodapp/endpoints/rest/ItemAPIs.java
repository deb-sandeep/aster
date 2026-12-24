package com.sandy.goodapp.endpoints.rest;

import com.sandy.goodapp.dao.Item;
import com.sandy.goodapp.service.ItemService;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ItemAPIs {
    private final ItemService service ;
    public ItemAPIs( ItemService service ) { this.service = service ; }
    public Iterable<Item> all() { return service.all() ; }
}
