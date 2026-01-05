package com.medical.backend.mapper;

import com.medical.backend.entity.RemoteOpLog;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface RemoteOpLogMapper {
    int insert(RemoteOpLog log);
}
