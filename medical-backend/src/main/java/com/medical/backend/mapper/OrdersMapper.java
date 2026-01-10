package com.medical.backend.mapper;

import com.medical.backend.entity.Orders;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface OrdersMapper {
    int insert(Orders order);

    Orders selectById(Long id);

    // Optimistic lock or simple update. Returns 1 if successful (status
    // transitioned from expectedOldStatus)
    int updateStatus(@Param("id") Long id, @Param("newStatus") Integer newStatus,
            @Param("oldStatus") Integer oldStatus);

    // Pessimistic Lock
    Orders selectByIdForUpdate(Long id);
}
