package com.laioffer.onlineorder.config;

import com.laioffer.onlineorder.model.CartDto;
import com.laioffer.onlineorder.model.MenuItemDto;
import com.laioffer.onlineorder.model.RestaurantDto;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.JacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.List;
import java.util.Map;

@Configuration
@Profile("redis")
public class RedisCacheConfig {

    @Bean
    public RedisCacheManager redisCacheManager(
            RedisConnectionFactory connectionFactory,
            ObjectMapper objectMapper
    ) {

        // 1. Define restaurant list type
        JavaType restaurantListType = objectMapper
                .getTypeFactory()
                .constructCollectionType(List.class, RestaurantDto.class);

        // 2. Define menu item list type
        JavaType menuListType = objectMapper
                .getTypeFactory()
                .constructCollectionType(List.class, MenuItemDto.class);

        // 3. Define shopping cart type
        JavaType cartType = objectMapper
                .getTypeFactory()
                .constructType(CartDto.class);

        // 4. Configure individual caches
        Map<String, RedisCacheConfiguration> cacheConfigurations = Map.of(
                "restaurants",
                createCacheConfig(objectMapper, restaurantListType, 60),

                "menus",
                createCacheConfig(objectMapper, menuListType, 60),

                "cart",
                createCacheConfig(objectMapper, cartType, 30)
        );

        // 5. Build Redis Cache Manager
        return RedisCacheManager.builder(connectionFactory)
                .withInitialCacheConfigurations(cacheConfigurations)
                .disableCreateOnMissingCache()
                .transactionAware()
                .build();
    }

    private RedisCacheConfiguration createCacheConfig(
            ObjectMapper objectMapper,
            JavaType javaType,
            long ttlSeconds
    ) {

        // Configure JSON serialization for cache values
        JacksonJsonRedisSerializer<Object> serializer =
                new JacksonJsonRedisSerializer<>(objectMapper, javaType);

        return RedisCacheConfiguration.defaultCacheConfig()

                // Set cache expiration time
                .entryTtl(Duration.ofSeconds(ttlSeconds))

                // Prevent caching null values
                .disableCachingNullValues()

                // Add application-specific key prefix
                .prefixCacheNameWith("foodiehub:")

                // Serialize keys as strings
                .serializeKeysWith(
                        RedisSerializationContext.SerializationPair
                                .fromSerializer(new StringRedisSerializer())
                )

                // Serialize values as JSON
                .serializeValuesWith(
                        RedisSerializationContext.SerializationPair
                                .fromSerializer(serializer)
                );
    }
}
