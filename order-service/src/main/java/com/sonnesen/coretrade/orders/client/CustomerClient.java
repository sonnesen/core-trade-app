package com.sonnesen.coretrade.orders.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import com.sonnesen.coretrade.orders.config.FeignClientConfig;
import com.sonnesen.coretrade.orders.dto.CustomerDto;

@FeignClient(name = "customer-service", url = "${customer-service.url}", configuration = FeignClientConfig.class)
public interface CustomerClient {

    @GetMapping("/v1/customers/{id}")
    CustomerDto getCustomerById(@PathVariable("id") String id);
}
