package com.medical.backend.mapper;

import com.medical.backend.entity.Wallet;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.math.BigDecimal;

@Mapper
public interface WalletMapper {
    Wallet selectByUserId(Long userId);

    int decreaseBalance(@Param("userId") Long userId, @Param("amount") BigDecimal amount);

    // Pessimistic Lock
    Wallet selectByUserIdForUpdate(Long userId);
}
