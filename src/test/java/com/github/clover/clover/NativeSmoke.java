package com.github.clover.clover;

import com.github.nkinsp.clover.code.RepositoryFactoryBean;
import com.github.nkinsp.clover.query.QueryWrapper;
import com.github.nkinsp.clover.util.EntityMapperManager;

public class NativeSmoke {
    public static void main(String[] args) throws Exception {
        var user = new User();
        var field = EntityMapperManager.getEntityMapper(User.class).getByFieldName("userName");
        field.invokeSet(user, "native");
        if (!"native".equals(field.invokeGet(user))) throw new AssertionError("Bean access");
        var query = new QueryWrapper<>(User.class);
        query.eq("id", 100).select(User.class);
        String sql = query.buildSql();
        if (!sql.contains("id") || !sql.contains("user_name")) throw new AssertionError(sql);
        var factory = new RepositoryFactoryBean();
        factory.setRepositoryInterfaceClassName(args[0]);
        var repository = (UserRepository) factory.getObject();
        if (repository.tableInfo().getEntityClass() != User.class) throw new AssertionError("Proxy");
        System.out.println("NativeSmoke OK " + sql);
    }
}
