package com.devapix.api_subscription_service.dto.response;

import lombok.Data;

import java.util.Date;


@Data
public class ApiCatalogResponse {

    private Integer id;
    private Integer ownerId;
    private Integer categoryId;
    private String name;
    private String description;
    private String baseUrl;
    private String visibility;
    private int price;
    private int requestLimit;
    private Date createdAt;
    private Date updatedAt;
}
