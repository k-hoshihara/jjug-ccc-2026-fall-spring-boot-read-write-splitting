package com.example.replica.mybatis;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** 登録と更新のサンプル用マッパー。 */
@Mapper
public interface ItemMapper {

    @Select("SELECT name FROM item WHERE id = #{id}")
    String findName(@Param("id") long id);

    @Insert("INSERT INTO item (id, name) VALUES (#{id}, #{name})")
    void insert(@Param("id") long id, @Param("name") String name);

    @Update("UPDATE item SET name = #{name} WHERE id = #{id}")
    void update(@Param("id") long id, @Param("name") String name);
}
