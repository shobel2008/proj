//package com.cognicx.ivx.ami;
//
//import com.cognicx.ivx.service.AsteriskService;
//import com.cognicx.ivx.util.Encryption;
//import org.asteriskjava.live.AsteriskServer;
//import org.asteriskjava.live.DefaultAsteriskServer;
//import org.asteriskjava.manager.ManagerConnection;
//import org.asteriskjava.manager.ManagerEventListener;
//import org.asteriskjava.manager.event.QueueMemberStatusEvent;
//import org.asteriskjava.manager.event.*;
//import org.slf4j.Logger;
//import org.slf4j.LoggerFactory;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.beans.factory.annotation.Value;
//import org.springframework.context.annotation.Bean;
//import org.springframework.context.annotation.Configuration;
//
//@Configuration
//public class AsteriskConn implements ManagerEventListener {
//
//    @Value("${asterisk.manager.host}")
//    private String host;
//
//    @Value("${asterisk.manager.port}")
//    private int port;
//
//    @Value("${asterisk.manager.username}")
//    private String username;
//
//    @Value("${asterisk.manager.password}")
//    private String password;
//
//    @Autowired
//    AsteriskService asteriskService;
//
//    private static final Logger logger = LogManager.getLogger(AsteriskConn.class);
//
//    @Bean
//    public ManagerConnection asteriskManagerConnection() throws Exception {
//        String plainTextpassword = Encryption.decryptDbandAMI(password);
//        AsteriskServer asteriskServer = new DefaultAsteriskServer(host, port, username, plainTextpassword);
//        ManagerConnection managerConnection = asteriskServer.getManagerConnection();
//        try {
//            managerConnection.login();
//            managerConnection.addEventListener(this);
//            managerConnection.registerUserEventClass(calldialEvent.class);
//            managerConnection.registerUserEventClass(callhangupEvent.class);
//            managerConnection.registerUserEventClass(callconnecedEvent.class);
//            //Queue event
//            managerConnection.registerUserEventClass(queueenter.class);
//            managerConnection.registerUserEventClass(dialagent.class);
//            managerConnection.registerUserEventClass(connectagent.class);
//            managerConnection.registerUserEventClass(customerdisconnect.class);
//        } catch (Exception e) {
//            e.printStackTrace();
//        }
//        return managerConnection;
//    }
//
//    /*
//     * @Override public void onManagerEvent(ManagerEvent event) { if(event
//     * instanceof UserEvent) { logger.info("Event :"+event.toString()); UserEvent
//     * userEvent=(UserEvent) event; if(event instanceof calldialEvent) {
//     * calldialEvent callDial=(calldialEvent) event;
//     * logger.info("Dial Event Invoked");
//     * //asteriskService.insertDialContDetails(userEvent); }else if(event instanceof
//     * callconnecedEvent) { callconnecedEvent callConn=(callconnecedEvent) event;
//     * asteriskService.insertActiveContDetails(userEvent); }else if(event instanceof
//     * callhangupEvent) { callhangupEvent callhang=(callhangupEvent) event;
//     * asteriskService.updateActiveContDetails(userEvent); }else if(event instanceof
//     * QueueMemberEvent) { logger.info("QueueMemberEvent Invoked"); QueueMemberEvent
//     * queueMemEvent=(QueueMemberEvent) event;
//     * asteriskService.updateQueueMemEvent(queueMemEvent); }else if(event instanceof
//     * QueueMemberStatusEvent) { logger.info("QueueMember Status Event Invoked"); //
//     * asteriskService.handleQueueMemberStatusEvent((QueueMemberStatusEvent) event);
//     * //QueueMemberStatusEvent queStatusEvent=(QueueMemberStatusEvent) event;
//     * QueueMemberStatusEvent queueMemberStatusEvent = (QueueMemberStatusEvent)
//     * event; // Handle QueueMemberStatusEvent
//     * asteriskService.handleQueueMemberStatusEvent(queueMemberStatusEvent); } } }
//     *
//     * // @Override // public void onManagerEvent(ManagerEvent event) { ////
//     * logger.info("Received event: {}", event); // if (event instanceof
//     * QueueMemberStatusEvent) { // logger.info("Received QueueMemberStatusEvent");
//     * // QueueMemberStatusEvent queueMemberStatusEvent = (QueueMemberStatusEvent)
//     * event; //
//     * asteriskService.handleQueueMemberStatusEvent(queueMemberStatusEvent); // } //
//     * }
//     *
//     */
//
//
//    @Override
//    public void onManagerEvent(ManagerEvent event) {
//        if (event instanceof UserEvent) {
//            UserEvent userEvent = (UserEvent) event;
//            if (event instanceof queueenter) {
//                queueenter queueenterevet = (queueenter) event;
//                logger.info("queueenter Invoked: " + event);
//                asteriskService.queueenterdetails(userEvent);
//            } else if (event instanceof dialagent) {
//                asteriskService.dialagentdetails(userEvent);
//                logger.info("dialagent Event Invoked: " + event);
//            } else if (event instanceof connectagent) {
//                asteriskService.connectagentdetails(userEvent);
//                logger.info("connectagent Event Invoked: " + event);
//            }
//            else if (event instanceof customerdisconnect) {
//                asteriskService.customerdisconnectdetails(userEvent);
//                logger.info("customerdisconnect Event Invoked: " + event);
//            }
//			/*else if (event instanceof callconnecedEvent) {
//				asteriskService.insertActiveContDetails(userEvent);
//				logger.info("Dial callconnecedEvent Event Invoked: " + event);
//			} else if (event instanceof callhangupEvent) {
//				asteriskService.updateActiveContDetails(userEvent);
//				logger.info("Dial callhangupEvent Event Invoked: " + event);
//			}*/
//
//
//        } else if (event instanceof QueueMemberAddedEvent) {
//            logger.info("In Queue Member Added Event");
//            asteriskService.insertMember((QueueMemberAddedEvent) event);
//            asteriskService.handleQueueMemberStatusEvent((QueueMemberAddedEvent) event);
//        } else if (event instanceof QueueMemberRemovedEvent) {
//            logger.info("In Queue Member Removed Event");
//            asteriskService.removeMember((QueueMemberRemovedEvent) event);
//        } else if (event instanceof QueueMemberStatusEvent) {
//            logger.info("In Queue Member Status Event");
//            asteriskService.updateMember((QueueMemberStatusEvent) event);
//            asteriskService.handleQueueMemberStatusEvent((QueueMemberStatusEvent) event);
//        }
//        //QueueMemberPause
//        //11/07
//        	else if (event instanceof QueueMemberPauseEvent) {
//        		logger.info("In Queue Member Paused Event received");
//        		asteriskService.handleQueueMemberPauseEvent((QueueMemberPauseEvent) event);
//            logger.info("In Queue Member Paused Event received");
//            asteriskService.updatePauseMember((QueueMemberPauseEvent) event);
//        	}else if (event instanceof QueueCallerAbandonEvent) {
//            logger.info("In Queue caller Abandoned Event");
//            asteriskService.callerAbandoned((QueueCallerAbandonEvent) event);
//        }else if(event instanceof QueueCallerLeaveEvent) {
//            logger.info("In Queue Caller Leave Event");
//            asteriskService.callerLeaveQueue((QueueCallerLeaveEvent) event);
//        }else if(event instanceof QueueCallerJoinEvent) {
//            logger.info("In Queue Caller Joint Event");
//            asteriskService.callsOffered((QueueCallerJoinEvent) event);
//        }
//    }
//}
