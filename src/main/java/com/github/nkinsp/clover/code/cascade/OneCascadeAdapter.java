package com.github.nkinsp.clover.code.cascade;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import com.github.nkinsp.clover.query.QueryWrapper;
import com.github.nkinsp.clover.util.EntityMapperManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.CollectionUtils;

import com.github.nkinsp.clover.code.BaseRepository;
import com.github.nkinsp.clover.code.DbContext;
import com.github.nkinsp.clover.enums.JoinType;
import com.github.nkinsp.clover.result.Rows;
import com.github.nkinsp.clover.table.CascadeInfo;
import com.github.nkinsp.clover.table.EntityFieldInfo;
import com.github.nkinsp.clover.table.EntityMapper;
import com.github.nkinsp.clover.table.TableInfo;
import com.github.nkinsp.clover.util.ObjectUtils;
import org.springframework.util.StringUtils;

@Slf4j
public class OneCascadeAdapter implements CascadeAdapter{

	
	@Override
	public JoinType joinType() {
		// TODO Auto-generated method stub
		return JoinType.ONE;
	}



	@Override
	public <E,R> void adapter(DbContext dbContext,TableInfo<E> tableInfo,EntityMapper mapper,List<R> data, EntityFieldInfo entityFieldInfo) {
	
	
		if (CollectionUtils.isEmpty(data)) {
			return;
		}

		CascadeInfo info = entityFieldInfo.getCascadeInfo();
		EntityFieldInfo joinColumnField = mapper.get(info.getJoinColumn());
		List<Object> joinFieldValues = data.stream()
				.map(joinColumnField::invokeGet)
				.filter(Objects::nonNull)
				.distinct()
				.collect(Collectors.toList());

		if(CollectionUtils.isEmpty(joinFieldValues)){
			return;
		}

		Class<?> joinTable = info.getJoinTable();


		//
		if(StringUtils.hasText(info.getInverseColumn())){
			inverseColumnAdapter(info,dbContext,joinTable,joinColumnField,joinFieldValues,data);
			return;
		}

		BaseRepository<Object, ?> repository = dbContext.createRepository(joinTable);

		TableInfo<?> joinTableInfo = repository.tableInfo();

		EntityMapper entityMapper = EntityMapperManager.getEntityMapper(info.getResultTypeClass());



		Rows<?> rows = repository.findByIds(entityMapper.getEntityClass(),joinFieldValues);

		if(CollectionUtils.isEmpty(rows)){
			return;
		}

		EntityFieldInfo idFieldInfo = entityMapper.get(joinTableInfo.getPrimaryKeyName());

		Map<Object, ?> joinDataMap = rows.toMap(idFieldInfo::invokeGet, v->ObjectUtils.copy(info.getResultTypeClass(), v));
		
		
		for (Object object : data) {
			
			Object key = joinColumnField.invokeGet(object);
			
			entityFieldInfo.invokeSet(object, joinDataMap.get(key));
			
			
		}

		
	}

	private <E,R> void inverseColumnAdapter(CascadeInfo info,DbContext dbContext, Class<E> joinTable,EntityFieldInfo joinColumnField , List<Object> joinFieldValues, List<R> data) {

//		log.info("info=>{}",info);
		BaseRepository<Object, E> repository = dbContext.createRepository(joinTable);

		TableInfo<E> joinTableInfo = repository.tableInfo();
		EntityMapper entityMapper = EntityMapperManager.getEntityMapper(info.getResultTypeClass());
		EntityFieldInfo fieldInfo = entityMapper.get(info.getInverseColumn());




		Class<?> entityClass = entityMapper.getEntityClass();


		var query = new QueryWrapper<>(joinTableInfo.getEntityClass());
		query.where("");
		query.in(fieldInfo.getColumnName(),joinFieldValues.toArray());
		Rows<?> rows = repository.findRowsOf(entityClass, query);

		Map<Object,Object> hashMap = new HashMap<>();

		for (var row :rows){
			Object key = fieldInfo.invokeGet(row);
			hashMap.put(key,row);
		}

		for (var object : data) {

			Object key = joinColumnField.invokeGet(object);
			fieldInfo.invokeSet(object, hashMap.get(key));

		}




	}

}
