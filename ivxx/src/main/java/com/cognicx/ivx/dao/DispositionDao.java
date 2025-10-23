package com.cognicx.ivx.dao;

import java.util.List;

import com.cognicx.ivx.Request.DispositionDetRequest;


public interface DispositionDao {
	List<Object[]> getDispositionDetail();
	List<Object[]> getDispositionCodeDetail(String DispName);
	String creatDispositionDetail(DispositionDetRequest dispositionDetRequest);
	String updateDispositionDetail(DispositionDetRequest dispositionDetRequest);

    boolean validateDisposition(DispositionDetRequest dispositionDetRequest);
}
