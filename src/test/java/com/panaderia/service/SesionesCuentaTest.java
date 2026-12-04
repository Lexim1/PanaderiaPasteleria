package com.panaderia.service;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.core.userdetails.User;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import static org.junit.jupiter.api.Assertions.*;
class SesionesCuentaTest {
 @Test void soloExpiraElUsuarioModificadoDespuesDelCommit(){
  var registro=new SessionRegistryImpl();var uno=User.withUsername("cajero").password("hash").roles("CAJERO").build();var otro=User.withUsername("admin").password("hash").roles("ADMIN").build();
  registro.registerNewSession("sesion1",uno);registro.registerNewSession("sesion2",otro);
  TransactionSynchronizationManager.initSynchronization();
  try{new SesionesCuenta(registro).invalidarTrasConfirmar("cajero");assertFalse(registro.getSessionInformation("sesion1").isExpired());for(var s:TransactionSynchronizationManager.getSynchronizations())s.afterCommit();assertTrue(registro.getSessionInformation("sesion1").isExpired());assertFalse(registro.getSessionInformation("sesion2").isExpired());}
  finally{TransactionSynchronizationManager.clearSynchronization();}
 }
 @Test void rollbackNoCierraSesion(){var registro=new SessionRegistryImpl();registro.registerNewSession("sesion","cajero");TransactionSynchronizationManager.initSynchronization();try{new SesionesCuenta(registro).invalidarTrasConfirmar("cajero");for(var s:TransactionSynchronizationManager.getSynchronizations())s.afterCompletion(1);assertFalse(registro.getSessionInformation("sesion").isExpired());}finally{TransactionSynchronizationManager.clearSynchronization();}}
}
