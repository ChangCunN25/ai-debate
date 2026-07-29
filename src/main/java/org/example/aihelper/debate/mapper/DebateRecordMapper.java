package org.example.aihelper.debate.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.example.aihelper.debate.model.DebateRecord;

import java.util.List;

@Mapper
public interface DebateRecordMapper {

    int insert(DebateRecord record);

    List<DebateRecord> selectAll();

    DebateRecord selectById(Long id);
}
