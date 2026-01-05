package com.medical.backend.mapper;

import com.medical.backend.entity.LocalMessage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

@Mapper
public interface LocalMessageMapper {
    int insert(LocalMessage message);

    List<LocalMessage> selectPendingMessages(@Param("limit") int limit);

    int updateStatus(@Param("id") Long id, @Param("status") String status, @Param("retryCount") Integer retryCount);
}
