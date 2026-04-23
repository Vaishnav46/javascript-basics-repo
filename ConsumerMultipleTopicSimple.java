package training.exchange;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLEncoder;

import javax.jms.JMSException;
import javax.jms.Message;
import javax.jms.MessageConsumer;
import javax.jms.MessageListener;
import javax.jms.Session;
import javax.jms.TextMessage;
import javax.jms.Topic;

import org.apache.activemq.ActiveMQConnection;
import org.json.simple.JSONArray;
import org.json.simple.JSONObject;
import org.json.simple.parser.JSONParser;
import org.json.simple.parser.ParseException;

import training.exchange.util.EID_service;
import training.properties.Properties;

public class ConsumerMultipleTopicSimple
{
	
	public static String url = Properties.jmsurl;
	public static String tenantid =Properties.tenantid;
	public static String agent_id=Properties.agent_id;
	public static String agent_credentials =Properties.agent_credentials;
	
	public static void main(String[] args) throws JMSException, URISyntaxException
	{
		System.out.println("Start");
		java.net.CookieManager cookieManager = new java.net.CookieManager();
		cookieManager.setCookiePolicy(java.net.CookiePolicy.ACCEPT_ALL);
		java.net.CookieHandler.setDefault(cookieManager);
		
		ActiveMQConnection connection = ActiveMQConnection.makeConnection(agent_id,agent_credentials,url);
		
		// need to setClientID value, any string value you wish
		connection.setClientID("KV_" + System.currentTimeMillis());
        
        try
        {
        	connection.start();
        }
        catch(Exception e)
        {
            System.err.println("NOT CONNECTED!!!");
        }
        
        Session session = connection.createSession(false,Session.AUTO_ACKNOWLEDGE);
        
        System.out.println("----------------------------------------");
        System.out.println("Subscribing to following topics new:");
       
        //String topicname_user ="3dsevents." + tenantid +".3dspace.user";
        String topicname_user ="3dsevents." + tenantid +".3DSpace.user";
        System.out.println(topicname_user);
        Topic topic_user = session.createTopic(topicname_user);
        
        MessageConsumer consumer_user = session.createDurableSubscriber(topic_user,"Events_Durable_Subscriber_3dspace_user_01");
        
       //topic 3dsevents.$tenant.3dspace.user
        MessageListener listener_user = new MessageListener()
        {
            public void onMessage(Message message)
            {
                try {
                	if (message instanceof TextMessage)
                	{
                	    TextMessage textMessage = (TextMessage) message;
                	    String json_stream = textMessage.getText();

                	    JSONParser parser = new JSONParser();
                	    JSONObject jsonObject = (JSONObject) parser.parse(json_stream);

                	    JSONObject datajson = (JSONObject) jsonObject.get("data");

                	    if (datajson != null)
                	    {
                	        String eventType = (String) datajson.get("eventType");

                	        //  Step 1: Check statusChanged
                	        if ("statusChanged".equalsIgnoreCase(eventType))
                	        {
                	            String predicate = (String) datajson.get("predicate");

                	            // Step 2: Check state change
                	            if ("state".equalsIgnoreCase(predicate))
                	            {
                	                JSONObject objectJson = (JSONObject) datajson.get("object");

                	                if (objectJson != null && objectJson.get("Value") != null)
                	                {
                	                    String newState = objectJson.get("Value").toString();
                	                    System.out.println("New State: " + newState);

                	                    //  Step 3: Check RELEASED
                	                    if ("RELEASED".equalsIgnoreCase(newState))
                	                    {
                	                        JSONObject subjectjson = (JSONObject) datajson.get("subject");

                	                        if (subjectjson != null)
                	                        {
                	                            String type = (String) subjectjson.get("type");
                	                            String id = (String) subjectjson.get("identifier");

                	                            System.out.println("Type: " + type);
                	                            System.out.println("ID: " + id);

                	                            //  Step 4: Check Document
                	                            if (type != null && type.toLowerCase().contains("document"))
                	                            {
                	                                System.out.println("Document Released Detected");
                	                                System.out.println("Document ID: " + id);
                	                                System.out.println("\n===== EVENT DEBUG =====");
                	                                System.out.println("Event User        : " + datajson.get("user"));
                	                                System.out.println("Event Auth Context: " + datajson.get("authorization"));
                	                                System.out.println("=======================\n");
                	                                EID_service service = new EID_service(id);
                	                                service.prepareAuthorizationHeaderValue();
                	                                service.getDocumentAndReferences();
                	                            }
                	                            else
                	                            {
                	                                System.out.println("Not a document... Ignored");
                	                            }
                	                        }
                	                    }
                	                }
                	            }
                	        }
                	    }
                	}
                    else
                    {
                    	System.out.println("No text-message");
                    }
                } 
                catch (Exception e)
                {
                    System.out.println("Caught:" + e);
                    e.printStackTrace();
                }
            }
        };
        
        consumer_user.setMessageListener(listener_user);
	}
		
}
