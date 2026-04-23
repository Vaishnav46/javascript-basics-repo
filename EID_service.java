package training.exchange.util;

import java.io.UnsupportedEncodingException;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
//import java.net.CookieHandler;
//import java.net.CookieManager;
//import java.net.CookieStore;
//import java.net.HttpCookie;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.text.DecimalFormat;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.json.simple.JSONArray;
import org.json.simple.JSONObject;
import org.json.simple.parser.JSONParser;

import training.properties.Properties;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

public class EID_service {
	public static String agent_id = Properties.agent_id;
	public static String agent_credentials = Properties.agent_credentials;

	public String _sec_context = Properties.sec_context;

	public static String _tenant = Properties.tenantid;
	public static String _passport3ds_url_str = Properties.passport3ds_url_str;
	public static String _space3ds_url_str = Properties.space3ds_url_str;

	public static String _csrf_token_url = _space3ds_url_str + "/resources/v1/application/CSRF" + "?tenant=" + _tenant;
	public static String _csrf_token = "";
	
	public final String CDOC_TABLE = "crd_docs";
	public String ATTRIBUTE_TABLE = "crd_attribs";
	public String DPSAC_ATTRIBUTE_TABLE = "dpsac1";

	// public static CookieManager cookieManager = new CookieManager();

	public String _basicauthentication = "";

	// to be changed for each exchange job
	public String physicalid = null; // physicalid of the EID

	public static HttpClient httpClient = null;

	HashMap<String, String> headers = new HashMap<String, String>() {
		{
			put("Authorization", _basicauthentication);
			put("SecurityContext", _sec_context);
		}
	};

	public EID_service(String id) {
		physicalid = id;

		// HTTPClient
		httpClient = HttpClient.newBuilder().cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL))
				.followRedirects(HttpClient.Redirect.ALWAYS).build();
	}

	public EID_service() {

		// HTTPClient
		httpClient = HttpClient.newBuilder().cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL))
				.followRedirects(HttpClient.Redirect.ALWAYS).build();
	}

	public String prepareAuthorizationHeaderValue() throws UnsupportedEncodingException {
		// Basic authentication for openness agent
		String loginandpassword = agent_id + ":" + agent_credentials;
		String base64encodedString = Base64.getEncoder().encodeToString(loginandpassword.getBytes("utf-8"));

		_basicauthentication = "Basic " + base64encodedString;

		System.out.println("_basicauthentication: " + _basicauthentication);
		return _basicauthentication;
	}

	static public HttpResponse<String> load_url(HttpClient client, String method, String content_type, String post_data,
			String sURL, HashMap<String, String> headers) throws Exception {

		HttpRequest.Builder requestbuilder = HttpRequest.newBuilder().uri(URI.create(sURL))
				.method(method, HttpRequest.BodyPublishers.ofString(post_data.toString()))
				.setHeader("Content-Type", content_type).setHeader("Accept", "application/json");

		for (Map.Entry<String, String> entry : headers.entrySet()) {
			// System.out.println("Key = " + entry.getKey() + ", Value = " +
			// entry.getValue());
			requestbuilder.setHeader(entry.getKey(), entry.getValue());

		}

		HttpRequest request = requestbuilder.build();

		HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

		// System.out.println(response.body());
		//System.out.println("connection url [" + sURL + "] " + response.statusCode());

		return response;
	}
	
	public Connection getDBConnection()
	{
	    Connection conn = null;

	    try
	    {
	        Class.forName("org.postgresql.Driver");

	        conn = DriverManager.getConnection(
	            "jdbc:postgresql://192.168.221.68:5432/crd",
	            "plm",
	            "crd247"
	        );

	        conn.setAutoCommit(false);
	    }
	    catch (Exception e)
	    {
	        e.printStackTrace();
	    }

	    return conn;
	}

	@SuppressWarnings("unchecked")
	public void getDocumentAndReferences() throws Exception {
	    Connection connection = null;

	    try {
	        //connection = getDBConnection();

	        String url = _space3ds_url_str + "/resources/v1/modeler/documents/" + physicalid + "?tenant=" + _tenant;

	        HashMap<String, String> headers = new HashMap<String, String>() {{
	            put("Authorization", _basicauthentication);
	            put("SecurityContext", _sec_context);
	            put("Accept", "application/json");
	        }};

	        HttpResponse<String> response = load_url(httpClient, "GET", "application/json", "", url, headers);

	        String body = response.body();

	        if (response.statusCode() != 200) {
	            throw new Exception("API call failed: " + response.statusCode());
	        }

	        JSONParser parser = new JSONParser();
	        JSONObject json = (JSONObject) parser.parse(body);
	        JSONArray dataArr = (JSONArray) json.get("data");

	        if (dataArr != null && !dataArr.isEmpty()) {

	            JSONObject doc = (JSONObject) dataArr.get(0);
	            JSONObject dataElements = (JSONObject) doc.get("dataelements");

	            String title = (String) dataElements.get("title");
	            String revision = (String) dataElements.get("revision");
	            String docType = (String) dataElements.get("ELGI_CA_DocumentType");
	            String crdModified = (String) dataElements.get("modified");

	            String effDate = "";

	            if (crdModified != null) {
	                Instant instant = Instant.parse(crdModified);
	                ZonedDateTime zdt = instant.atZone(ZoneId.of("Asia/Kolkata"));
	                effDate = zdt.format(DateTimeFormatter.ofPattern("dd-MM-yyyy"));
	            }
	            
	            //boolean hasPrev = hasPreviousRevision(physicalid);

	            if ("CRD".equalsIgnoreCase(docType)) {
	            	
	            boolean hasPrev = hasPreviousRevision(physicalid);

	             if (!hasPrev)
	             {
	                List<Map<String, Object>> mapList =
	                        getReferenceDataMapList(title, revision, effDate, connection);

	                for (Map<String, Object> row : mapList) {
	                    System.out.println("===== FINAL OUTPUT =====");
	                    for (Entry<String, Object> entry : row.entrySet()) {
	                        System.out.println(entry.getKey() + " : " + entry.getValue());
	                    }
	                }
	             }
	             else
	             {
	                 System.out.println(" Previous revision exists → handle/skip");

	                 // expirePreviousRevCRD(...)
	             }
	            } else {
	                System.out.println("Not a CRD document → Skipping");
	            }
	        } else {
	            System.out.println("No document data found");
	        }
	        
	        //connection.commit();

	    } catch (Exception e) {

	        if (connection != null) {
	            try { connection.rollback(); } catch (Exception ex) {}
	        }

	        throw e;

	    } finally {

	        if (connection != null) {
	            try { connection.close(); } catch (Exception e) {}
	        }
	    }
	}
	
	@SuppressWarnings("unchecked")
	public boolean hasPreviousRevision(String physicalId)
	{
	    System.out.println("\n===== REVISION CHECK START =====");
	    System.out.println("Physical ID : " + physicalId);

	    try
	    {
	        // 🔹 STEP 1: CSRF CALL
	        String csrfUrl = _space3ds_url_str + "/resources/v1/application/CSRF?tenant=" + _tenant;

	        HashMap<String, String> csrfHeaders = new HashMap<>();
	        csrfHeaders.put("Authorization", _basicauthentication);
	        csrfHeaders.put("SecurityContext", _sec_context);
	        csrfHeaders.put("Accept", "application/json");

	        System.out.println("CSRF URL : " + csrfUrl);

	        HttpResponse<String> csrfResp =
	                load_url(httpClient, "GET", "application/json", "", csrfUrl, csrfHeaders);

	        System.out.println("CSRF STATUS : " + csrfResp.statusCode());
	        System.out.println("CSRF RESPONSE : " + csrfResp.body());

	        if (csrfResp.statusCode() != 200)
	        {
	            System.out.println(" CSRF FAILED");
	            return false;
	        }

	        JSONObject csrfJson = (JSONObject) new JSONParser().parse(csrfResp.body());

	        String csrfToken = null;

	        // 🔹 Try format 1: data[]
	        JSONArray dataArr = (JSONArray) csrfJson.get("data");
	        if (dataArr != null && !dataArr.isEmpty())
	        {
	            JSONObject obj = (JSONObject) dataArr.get(0);
	            csrfToken = (String) obj.get("value");
	            System.out.println("CSRF TOKEN (data[]) : " + csrfToken);
	        }

	        // 🔹 Try format 2: csrf{}
	        if (csrfToken == null)
	        {
	            JSONObject csrfObj = (JSONObject) csrfJson.get("csrf");
	            if (csrfObj != null)
	            {
	                csrfToken = (String) csrfObj.get("value");
	                System.out.println("CSRF TOKEN (csrf{}) : " + csrfToken);
	            }
	        }

	        if (csrfToken == null)
	        {
	            System.out.println(" CSRF TOKEN NOT FOUND");
	            return false;
	        }

	        // 🔹 STEP 2: REVISION API CALL
	        String url = _space3ds_url_str + "/resources/v1/modeler/dslc/version/getGraph?tenant=" + _tenant;

	        HashMap<String, String> headers = new HashMap<>();
	        headers.put("Authorization", _basicauthentication);
	        headers.put("SecurityContext", _sec_context);
	        headers.put("ENO_CSRF_TOKEN", csrfToken);
	        headers.put("Content-Type", "application/json");
	        headers.put("Accept", "application/json");

	        String requestBody = "{ \"data\": [{ \"id\": \"" + physicalId + "\" }] }";

	        System.out.println("REVISION API URL : " + url);
	        System.out.println("REQUEST BODY : " + requestBody);

	        HttpResponse<String> response =
	                load_url(httpClient, "POST", "application/json", requestBody, url, headers);

	        System.out.println("REVISION STATUS : " + response.statusCode());
	        System.out.println("REVISION RESPONSE : " + response.body());

	        if (response.statusCode() != 200)
	        {
	            System.out.println(" REVISION API FAILED");
	            return false;
	        }

	        // 🔹 STEP 3: PARSE RESPONSE
	        JSONObject json = (JSONObject) new JSONParser().parse(response.body());
	        JSONArray results = (JSONArray) json.get("results");

	        if (results == null || results.isEmpty())
	        {
	            System.out.println(" No results in revision response");
	            return false;
	        }

	        JSONObject obj = (JSONObject) results.get(0);
	        JSONArray versions = (JSONArray) obj.get("versions");

	        if (versions == null)
	        {
	            System.out.println(" Versions is null");
	            return false;
	        }

	        System.out.println("Versions Count : " + versions.size());

	        for (int i = 0; i < versions.size(); i++)
	        {
	            JSONObject v = (JSONObject) versions.get(i);
	            System.out.println("Revision Found : " + v.get("revision"));
	        }

	        boolean hasPrev = versions.size() > 1;

	        System.out.println("HAS PREVIOUS REVISION : " + hasPrev);
	        System.out.println("===== REVISION CHECK END =====\n");

	        return hasPrev;
	    }
	    catch (Exception e)
	    {
	        System.out.println(" EXCEPTION IN REVISION CHECK");
	        e.printStackTrace();
	        return false;
	    }
	}
	
	@SuppressWarnings("unchecked")
	public List<Map<String, Object>> getReferenceDataMapList(String crdName, String crdRevision, String effDate, Connection connection) throws Exception
	{
	    List<Map<String, Object>> mapList = new ArrayList<>();

	    String relName = URLEncoder.encode("Reference Document", "UTF-8").replace("+", "%20");
	    String[] directions = {"from", "to"};

	    JSONObject specSheetObj = null;

	    //  store latest TPL (SearchKeyII → doc)
	    Map<String, JSONObject> latestTplMap = new HashMap<>();
	    List<Map<String, String>> productDocs = new ArrayList<>();

	    for (String direction : directions)
	    {
	        String url = _space3ds_url_str + "/resources/v1/modeler/documents/parentId/"
	                + physicalid
	                + "?parentRelName=" + relName
	                + "&parentDirection=" + direction
	                + "&$mask=details"
	                + "&tenant=" + _tenant;

	        HttpResponse<String> response = load_url(httpClient, "GET", "application/json", "", url, headers);

	        JSONObject json = (JSONObject) new JSONParser().parse(response.body());
	        JSONArray dataArr = (JSONArray) json.get("data");

	        if (dataArr == null || dataArr.isEmpty()) continue;

	        for (Object obj : dataArr)
	        {
	            JSONObject doc = (JSONObject) obj;
	            JSONObject dataElements = (JSONObject) doc.get("dataelements");
	            String objectType = (String) doc.get("type");
	            
	          

	            // =========================
	            // FROM → capture SpecSheet
	            // =========================
	            if ("from".equals(direction) && "Document".equalsIgnoreCase(objectType))
	            	
	            {
	            	
	                String docType = (String) dataElements.get("ELGI_CA_DocumentType");
	                System.out.println("docTypeTemp :" + docType);
	                if ("Spec-Sheet".equalsIgnoreCase(docType))
	                {
	                    specSheetObj = doc;
	                    System.out.println(" SpecSheet captured");	
	                }
	                if ("Product Manual Document".equalsIgnoreCase(docType))
	                {
	                    String docId = (String) doc.get("id");

	                    System.out.println(" Product Manual Found → Fetching full structure");

	                    productDocs = getProductManualDocuments(docId); 
	                }

	            }

	            // =========================
	            // TO → collect latest VPMReference
	            // =========================
	            if ("to".equals(direction) && "VPMReference".equalsIgnoreCase(objectType))
	            {
	                String vpmId = (String) doc.get("id");
	                String revision = (String) dataElements.get("revision");

	                Map<String, String> engData = getEngItemDetails(vpmId);
	                String tpl = safe(engData.get("TPL"));

	                if (tpl.isEmpty()) continue;

	                if (latestTplMap.containsKey(tpl))
	                {
	                    JSONObject existing = latestTplMap.get(tpl);
	                    JSONObject existingData = (JSONObject) existing.get("dataelements");

	                    String existingRev = (String) existingData.get("revision");

	                    if (compareRevision(revision, existingRev) > 0)
	                    {
	                        latestTplMap.put(tpl, doc);
	                    }
	                }
	                else
	                {
	                    latestTplMap.put(tpl, doc);
	                }
	            }
	        }
	    }

	    // =========================
	    // PROCESS ONLY LATEST TPL
	    // =========================
	    for (Map.Entry<String, JSONObject> entry : latestTplMap.entrySet())
	    {
	        JSONObject doc = entry.getValue();
	        JSONObject dataElements = (JSONObject) doc.get("dataelements");

	        String vpmId = (String) doc.get("id");

	        // 🔹 TPL DATA
	        Map<String, String> specData = new HashMap<>();
	        Map<String, String> tplData = getTPLAttributes(vpmId, dataElements);

	        // 🔹 SPEC SHEET DATA (NEW)
	        if (specSheetObj != null)
	        {
	            specData = getSpecSheetAttributes(specSheetObj);
	            
	        }
	        else
	        {
	            System.out.println("SpecSheet is NULL for CRD: " + physicalid);
	        }
	        
	        String specId = (String) specSheetObj.get("id");
	        
	        System.out.println("SpecSheet ID: " + specId);
	        
	        List<Map<String, String>> subSheets = new ArrayList<>();

	        if (specId != null && !specId.isEmpty())
	        {
	            subSheets = getSubSheetAttributes(specId);
	        }

	       
	   
	        // 🔹 DOC INFO
	        Map<String, String> docMap = new HashMap<>();
	        docMap.put("CRD_REF", safe(crdName));
	        docMap.put("CRD_REV", safe(crdRevision));
	        docMap.put("EFF_DATE", safe(effDate));

	        // 🔹 FINAL STRUCTURE
	        Map<String, Object> finalMap = new HashMap<>();
	        finalMap.put("DOC_INFO", docMap);
	        finalMap.put("TPL_INFO", tplData);
	        finalMap.put("SPEC_SHEET", specSheetObj); 
	        finalMap.put("SPEC_INFO", specData);   
	        finalMap.put("SUBSHEET_INFO", subSheets);
	        finalMap.put("PRODUCT_MANUAL_DOCS", productDocs);

	        updateCRDAttr(connection, finalMap);
	        //  ROUTING
	         //handlePartData(finalMap);

	        mapList.add(finalMap);
	    }
	    
	    return mapList;
	}
	
	
	@SuppressWarnings("unchecked")
	public List<Map<String, String>> getProductManualDocuments(String parentDocId) throws Exception
	{
	    List<Map<String, String>> docList = new ArrayList<>();

	    String relName = URLEncoder.encode("Reference Document", "UTF-8").replace("+", "%20");

	    try
	    {
	        String url = _space3ds_url_str + "/resources/v1/modeler/documents/parentId/"
	                + parentDocId
	                + "?parentRelName=" + relName
	                + "&parentDirection=from"
	                + "&$mask=details"
	                + "&tenant=" + _tenant;

	        System.out.println("Product Manual Structure URL: " + url);

	        HashMap<String, String> headers = new HashMap<String, String>()
	        {{
	            put("Authorization", _basicauthentication);
	            put("SecurityContext", _sec_context);
	        }};

	        HttpResponse<String> response = load_url(httpClient, "GET", "application/json", "", url, headers);

	        JSONObject json = (JSONObject) new JSONParser().parse(response.body());
	        JSONArray dataArr = (JSONArray) json.get("data");

	        if (dataArr == null || dataArr.isEmpty())
	        {
	            System.out.println("⚠️ No Product Manual children found");
	            return docList;
	        }

	        for (Object obj : dataArr)
	        {
	            JSONObject doc = (JSONObject) obj;
	            JSONObject dataElements = (JSONObject) doc.get("dataelements");

	            String objectType = (String) doc.get("type");

	            if (!"Document".equalsIgnoreCase(objectType))
	                continue;

	            Map<String, String> map = new HashMap<>();

	            String docType = safe((String) dataElements.get("ELGI_CA_DocumentType"));
	            String title = safe((String) dataElements.get("title"));
	            String name = safe((String) dataElements.get("name"));
	            String id = safe((String) doc.get("id"));

	            map.put("DOC_TYPE", docType);
	            map.put("TITLE", title.isEmpty() ? name : title);
	            map.put("PHYSICAL_ID", id);

	            docList.add(map);

	            System.out.println("📄 Product Manual Child: " + map);
	        }
	    }
	    catch (Exception e)
	    {
	        throw new Exception("Error in getProductManualDocuments: " + e.getMessage());
	    }

	    return docList;
	}
	
	
	private int compareRevision(String r1, String r2)
	{
	    try
	    {
	        int n1 = Integer.parseInt(r1.replaceAll("[^0-9]", ""));
	        int n2 = Integer.parseInt(r2.replaceAll("[^0-9]", ""));
	        return Integer.compare(n1, n2);
	    }
	    catch (Exception e)
	    {
	        return r1.compareTo(r2);
	    }
	}
	
	private String safe(String value) {
		return value != null ? value : "";
	}
	
	@SuppressWarnings("unchecked")
	public Map<String, String> getTPLAttributes(String vpmId, JSONObject dataElements) throws Exception
	{
	    Map<String, String> tplMap = new HashMap<>();

	    // =========================
	    //  BASIC INFO (from VPMReference)
	    // =========================
	    tplMap.put("id", safe((String) dataElements.get("id")));
	    //tplMap.put("name", safe((String) dataElements.get("name")));
	    tplMap.put("revision", safe((String) dataElements.get("revision")));
	    tplMap.put("current", safe((String) dataElements.get("state"))); // equivalent of current

	    // =========================
	    //  ENG ITEM (SearchKey + Description)
	    // =========================
	    Map<String, String> engData = getEngItemDetails(vpmId);

	    tplMap.put("description", safe(engData.get("TPLDESC")));
	    tplMap.put("name", safe(engData.get("TPL")));
	    tplMap.put("Search Key II", safe(engData.get("TPL")));

	    // =========================
	    //  CLASSIFICATION ATTRIBUTES
	    // =========================
	    Map<String, String> classAttr = getClassificationAttributes(vpmId);

	    tplMap.put("Product Group Type", safe(classAttr.get("ELGI_CA_ProductGroupTypeELGI")));
	    tplMap.put("Elgi_ProductSegment", safe(classAttr.get("ELGI_CA_ProductSegment")));
	    tplMap.put("Elgi_ProductSeries", safe(classAttr.get("ELGI_CA_ProductSeries")));
	    tplMap.put("Elgi_CoolingType", safe(classAttr.get("ELGI_CA_CoolingType")));
	    tplMap.put("Elgi_Country", safe(classAttr.get("ELGI_CA_Country")));
	    tplMap.put("Elgi_DriveType", safe(classAttr.get("ELGI_CA_DriveType")));
	    tplMap.put("Elgi_FeatureVariant", safe(classAttr.get("ELGI_CA_FeatureVariant")));
	    tplMap.put("Elgi_LubType", safe(classAttr.get("ELGI_CA_LubType")));
	    tplMap.put("Elgi_ModelVariant", safe(classAttr.get("ELGI_CA_ModelVariant")));
	    tplMap.put("Elgi_MountingType", safe(classAttr.get("ELGI_CA_MountingType")));
	    tplMap.put("Elgi_PhaseVariant", safe(classAttr.get("ELGI_CA_PhaseVariant")));
	    tplMap.put("Elgi_PowerVariant", safe(classAttr.get("ELGI_CA_PowerVariant")));
	    tplMap.put("Elgi_PressureVariant", safe(classAttr.get("ELGI_CA_PressureVariant")));
	    tplMap.put("Elgi_VoltageVariant", safe(classAttr.get("ELGI_CA_VoltageVariant")));
	    tplMap.put("Elgi_MarketSegment", safe(classAttr.get("ELGI_CA_MarketSegment")));
	    tplMap.put("Elgi_LocoSegment", safe(classAttr.get("ELGI_CA_LocoSegment")));
	    
	    System.out.println("tplMap========="+tplMap);
	    return tplMap;
	}
	
	@SuppressWarnings("unchecked")
	public Map<String, String> getSpecSheetAttributes(JSONObject specSheet) throws Exception
	{
	    Map<String, String> specMap = new HashMap<>();

	    if (specSheet == null)
	    {
	        System.out.println("SpecSheet object is NULL");
	        return new HashMap<>();
	    }

	    String specId = (String) specSheet.get("id");
	    JSONObject dataElements = (JSONObject) specSheet.get("dataelements");

	    // =========================
	    //  BASIC INFO
	    // =========================
	    specMap.put("id", safe(specId));
	    specMap.put("name", safe((String)dataElements.get("ELGI_CA_DocumentName")));
	    specMap.put("type", safe((String) specSheet.get("type")));

	    specMap.put("revision", safe((String) dataElements.get("revision")));
	    specMap.put("current", safe((String) dataElements.get("state")));
	    specMap.put("latest", safe((String) dataElements.get("isLatestRevision")));
	    specMap.put("description", safe((String) dataElements.get("description")));

	    // =========================
	    // CLASSIFICATION ATTRIBUTES
	    // =========================
	    Map<String, String> classAttr = getClassificationAttributes(specId);

	    specMap.put("SpecUnit", safe(classAttr.get("ELGI_CA_SpecUnit")));
	    specMap.put("EngineModel", safe(classAttr.get("ELGI_CA_EngineModel")));
	    specMap.put("SkidorTrolley", safe(classAttr.get("ELGI_CA_SkidorTrolley")));
	    specMap.put("Voltage", safe(classAttr.get("ELGI_CA_Voltage")));
	    specMap.put("Freq", safe(classAttr.get("ELGI_CA_Freq")));
	    specMap.put("ProductModels", safe(classAttr.get("ELGI_CA_ProductModels")));
	    specMap.put("OFSACProductType", safe(classAttr.get("ELGI_CA_OFSACProductType")));

	    // =========================
	    //  FILE DETAILS (format.file.*)
	    // =========================
		/*
		 * JSONArray files = getFiles(specId);
		 * 
		 * if (files != null && !files.isEmpty()) { JSONObject file = (JSONObject)
		 * files.get(0); // first file
		 * 
		 * specMap.put("format.file.format", safe((String) file.get("format")));
		 * specMap.put("format.file.name", safe((String) file.get("name")));
		 * specMap.put("format.file.capturedfile", safe((String) file.get("id"))); }
		 */

	    return specMap;
	}
	
	@SuppressWarnings("unchecked")
	public List<Map<String, String>> getSubSheetAttributes(String specId) throws Exception
	{
	    List<Map<String, String>> subList = new ArrayList<>();

	    String url = _space3ds_url_str + "/resources/v1/modeler/documents/parentId/"
	            + specId
	            + "?parentRelName=Reference%20Document"
	            + "&parentDirection=from"
	            + "&$mask=details"
	            + "&tenant=" + _tenant;

	    System.out.println("SubSheet URL: " + url);

	    HttpResponse<String> response = load_url(httpClient, "GET", "application/json", "", url, headers);

	    JSONObject json = (JSONObject) new JSONParser().parse(response.body());
	    JSONArray dataArr = (JSONArray) json.get("data");

	    if (dataArr == null || dataArr.isEmpty())
	    {
	        System.out.println(" No Reference Documents found under SpecSheet");
	        return subList;
	    }

	    for (Object obj : dataArr)
	    {
	        JSONObject doc = (JSONObject) obj;
	        JSONObject dataElements = (JSONObject) doc.get("dataelements");

	        String docType = (String) dataElements.get("ELGI_CA_DocumentType");

	        //  FILTER ONLY SUBSHEET
	        if (!"Sub-Sheet".equalsIgnoreCase(docType))
	        {
	            continue;
	        }

	        String subId = (String) doc.get("id");
	        String subName = (String) dataElements.get("ELGI_CA_DocumentName");

	        System.out.println(" SubSheet Found: " + subName);

	        // 🔹 GET CLASSIFICATION ATTRIBUTES
	        Map<String, String> classAttr = getClassificationAttributes(subId);

	        Map<String, String> subMap = new HashMap<>();

	        // =========================
	        // BASIC
	        // =========================
	        subMap.put("id", safe(subId));
	        subMap.put("name", safe(subName));

	        // =========================
	        // ATTRIBUTES (MAPPING)
	        // =========================
	        subMap.put("Working Pressure Imperial", safe(classAttr.get("ELGI_CA_WorkingPressure_Imperial")));
	        subMap.put("Main Motor Rating Imperial", safe(classAttr.get("ELGI_CA_MainMotorRating_Imperial")));
	        subMap.put("Working Pressure SI", safe(classAttr.get("ELGI_CA_WorkingPressureSI")));
	        subMap.put("Main Motor Rating SI", safe(classAttr.get("ELGI_CA_MainMotorRatingSI")));
	        subMap.put("Free Air Delivery Imperial", safe(classAttr.get("ELGI_CA_FreeAirDelivery_Imperial")));
	        subMap.put("Nett Engine power output", safe(classAttr.get("ELGI_CA_NettEnginePowerOutput")));
	        subMap.put("Engine Make", safe(classAttr.get("ELGI_CA_EngineMake")));
	        subMap.put("Maximum Free Air Delivery", safe(classAttr.get("ELGI_CA_MaxFreeAirDelivery")));
	        subMap.put("Maximum Working Pressure", safe(classAttr.get("ELGI_CA_MaxWorkingPressure")));
	        subMap.put("Duty Cycle", safe(classAttr.get("ELGI_CA_DutyCycle")));

	        subList.add(subMap);
	    }

	    return subList;
	}
	
	@SuppressWarnings("unchecked")
	public void updateCRDAttr(Connection connection,Map mInputData) throws Exception
	{
	    try
	    {
	        // 🔹 Get TPL data (new structure)
	        Map<String, String> mTPLData = (Map<String, String>) mInputData.get("TPL_INFO");

	        if (mTPLData == null)
	        {
	            throw new Exception("TPL_INFO is missing in input data");
	        }

	        // 🔹 Extract values safely
	        String tplno = safe(mTPLData.get("Search Key II"));
	        String tplrev = safe(mTPLData.get("revision"));

	        String prodsegment = safe(mTPLData.get("Elgi_ProductSegment"));
	        String productseries = safe(mTPLData.get("Elgi_ProductSeries"));
	        String productgrouptype = safe(mTPLData.get("Product Group Type"));

	        System.out.println("===== ROUTING DEBUG =====");
	        System.out.println("TPL       : " + tplno);
	        System.out.println("Segment   : " + prodsegment);
	        System.out.println("Series    : " + productseries);
	        System.out.println("GroupType : " + productgrouptype);
	        System.out.println("==========================");

	        //  ROUTING LOGIC
	        if ((prodsegment.contains("ELECTRIC POWERED ROTARY SCREW") && productgrouptype.contains("EPSAC"))
	                || productgrouptype.contains("OFSAC")
	                || prodsegment.contains("ACCESSORIES")
	                || prodsegment.contains("Centrifugal")
	                || prodsegment.contains("Vacuum"))
	        {
	            partData(connection, mInputData);
	        	System.out.println("in line 607...");
	        }
	        else if (prodsegment.contains("DIESEL POWERED ROTARY SCREW") && productgrouptype.contains("DPSAC"))
	        {
	            partDataDPSAC(connection, mInputData);
	            System.out.println("in line 612...");
	        }
	        else if (prodsegment.contains("DIESEL POWERED ROTARY SCREW") && productgrouptype.contains("EPSAC"))
	        {
	            partData(connection, mInputData);
	            System.out.println("in line 617...");
	        }
	        else if ((prodsegment.contains("RECIPROCATING") && productseries.contains("INDUSTRIAL"))
	                || prodsegment.contains("RAILWAY"))
	        {
	            partDataReceip(connection, mInputData);
	            System.out.println("in line 623...");
	        }
	        else
	        {
	            throw new Exception("Invalid Product Series / Segment mapping");
	        }
	    }
	    catch (Exception ex)
	    {
	        ex.printStackTrace();
	        throw new Exception("Error updating attribute data: " + ex.getMessage());
	    }
	}
	
	
	
	@SuppressWarnings("unchecked")
	private JSONArray getFiles(String docId) throws Exception
	{
	    String url = _space3ds_url_str + "/resources/v1/modeler/documents/" 
	            + docId + "/files?tenant=" + _tenant;

	    HttpResponse<String> response = load_url(httpClient, "GET", "application/json", "", url, headers);

	    JSONObject json = (JSONObject) new JSONParser().parse(response.body());

	    return (JSONArray) json.get("data");
	}

	@SuppressWarnings("unchecked")
	public Map<String, String> getEngItemDetails(String vpmId) throws Exception {
		Map<String, String> result = new HashMap<>();

		String url = _space3ds_url_str + "/resources/v1/modeler/dseng/dseng:EngItem/" + vpmId
				+ "?$mask=dsmveng:EngItemMask.Details" + "&tenant=" + _tenant;

		HttpResponse<String> response = load_url(httpClient, "GET", "application/json", "", url, headers);

		JSONObject json = (JSONObject) new JSONParser().parse(response.body());
		JSONArray memberArr = (JSONArray) json.get("member");

		if (memberArr != null && !memberArr.isEmpty()) {
			JSONObject engItem = (JSONObject) memberArr.get(0);

			// TPL DESC
			String description = (String) engItem.get("description");

			// SearchKeyII
			JSONObject enterpriseAttr = (JSONObject) engItem.get("dseno:EnterpriseAttributes");
			String searchKey = "";

			if (enterpriseAttr != null) {
				searchKey = (String) enterpriseAttr.get("ELGI_SearchKeyII");
			}

			result.put("TPL", searchKey);
			result.put("TPLDESC", description);
		}

		return result;
	}

	@SuppressWarnings("unchecked")
	public Map<String, String> getClassificationAttributes(String vpmId) throws Exception {
		Map<String, String> classMap = new HashMap<>();

		String url = _space3ds_url_str + "/resources/v1/modeler/dslib/dslib:ClassifiedItem/" + vpmId
				+ "?$mask=dslib:ClassificationAttributesMask&tenant=" + _tenant;

		System.out.println("Classification URL: " + url);

		HttpResponse<String> response = load_url(httpClient, "GET", "application/json", "", url, headers);

		String body = response.body();
		//System.out.println("Classification Response: " + body);

		JSONParser parser = new JSONParser();
		JSONObject json = (JSONObject) parser.parse(body);

		// STEP 1: get "member"
		JSONArray members = (JSONArray) json.get("member");

		if (members == null || members.isEmpty())
			return classMap;

		JSONObject obj = (JSONObject) members.get(0);

		// STEP 2: get ClassificationAttributes
		JSONObject classAttrObj = (JSONObject) obj.get("ClassificationAttributes");

		if (classAttrObj == null)
			return classMap;

		JSONArray classMembers = (JSONArray) classAttrObj.get("member");

		// STEP 3: loop all classes
		for (Object classObj : classMembers) {
			JSONObject classItem = (JSONObject) classObj;

			JSONArray attributes = (JSONArray) classItem.get("Attributes");

			// STEP 4: loop attributes
			for (Object attrObj : attributes) {
				JSONObject attr = (JSONObject) attrObj;

				String name = (String) attr.get("name");
				//String value = (String) attr.get("value");
				
				Object valObj = attr.get("value");  
				String value = "";

				if (valObj != null)
				{
				    if (valObj instanceof Number)
				    {
				        double d = ((Number) valObj).doubleValue();

				        // Always keep decimal format
				        value = String.format("%.1f", d);
				    }
				    else
				    {
				        value = valObj.toString().trim();
				    }
				}

				classMap.put(name, value);

				//System.out.println(" CLASS ATTR → " + name + " : " + value);
			}
		}

		return classMap;
	}
	
	
	private String formatDecimal(String s, String pattern)
	{
	    try
	    {
	        if (s == null || s.trim().isEmpty())
	            s = "0";

	        double d = Double.parseDouble(s.trim());

	        DecimalFormat df = new DecimalFormat(pattern);
	        return df.format(d);
	    }
	    catch (Exception e)
	    {
	        return "0";
	    }
	}
	
	public String roundvalueonezero(String s)
	{
	    return formatDecimal(s, "0.0");
	}

	public String roundvaluetwozero(String s)
	{
	    return formatDecimal(s, "0.00");
	}

	public String roundvaluethreezero(String s)
	{
	    return formatDecimal(s, "0.000");
	}
	
	public String roundvalue(String s)
	{
	    try
	    {
	        if (s == null || s.trim().isEmpty())
	            s = "0";

	        double d = Double.parseDouble(s.trim());
	        return String.valueOf((int) Math.round(d));
	    }
	    catch (Exception e)
	    {
	        return "0";
	    }
	}
	
	private void trimEnd(StringBuilder sb)
	{
	    if (sb.length() > 0 && sb.charAt(sb.length() - 1) == ',')
	        sb.deleteCharAt(sb.length() - 1);
	}
	
	@SuppressWarnings("unchecked")
	public void partData(Connection connection, Map mInputData) throws Exception
	{
	    Map<String, String> finalMap = new HashMap<>(); // always return something

	    try
	    {
	        // =========================
	        // INPUT MAPS
	        // =========================
	        Map<String, String> tpl = (Map<String, String>) mInputData.get("TPL_INFO");
	        Map<String, String> spec = (Map<String, String>) mInputData.get("SPEC_INFO");
	        List<Map<String, String>> subs = (List<Map<String, String>>) mInputData.get("SUBSHEET_INFO");
	        Map<String, String> doc = (Map<String, String>) mInputData.get("DOC_INFO");
	        
	        if (tpl == null || spec == null || subs == null)
	        {
	            System.out.println(" Missing input data");
	            return;
	        }

	        // =========================
	        // TPL DATA
	        // =========================
	        String tplno = safe(tpl.get("Search Key II"));
	        String tplrev = safe(tpl.get("revision"));
	        String tpldesc = safe(tpl.get("description"));

	        String prodgroup = safe(tpl.get("Product Group Type"));
	        String prodsegment = safe(tpl.get("Elgi_ProductSegment"));
	        String prodseries = safe(tpl.get("Elgi_ProductSeries"));

	        String country = safe(tpl.get("Elgi_Country"));
	        String voltage = safe(tpl.get("Elgi_VoltageVariant"));
	        String phase = safe(tpl.get("Elgi_PhaseVariant"));
	        String cooling = safe(tpl.get("Elgi_CoolingType"));
	        String feature = safe(tpl.get("Elgi_FeatureVariant"));
	        String model = safe(tpl.get("Elgi_ModelVariant"));
	        String pressureVariant = safe(tpl.get("Elgi_PressureVariant"));
	        String driveType = safe(tpl.get("ELGI_CA_DriveType"));
	        String lubType = safe(tpl.get("ELGI_CA_LubType"));
	        String mountingType = safe(tpl.get("ELGI_CA_MountingType"));
	        
	      
	        // =========================
	        // PRODUCT GROUP (pg)
	        // =========================
	        String pg = "";
	        if (prodgroup.contains("Accessorie"))
	        {
	            pg = "ACCESSORIES";
	        }
	        else if (prodgroup.contains("(") && prodgroup.contains(")"))
	        {
				
	            pg = prodgroup.substring(prodgroup.indexOf("(")+1, prodgroup.indexOf(")"));
	        }
	        else
	        {	
	            pg = prodgroup;
	        }

	        // =========================
	        // MAIN CONDITION (AS-IS)
	        if (
	        		// =========================
	            "EQ".equals(prodseries) ||
	            "EV".equals(prodseries) ||
	            "EG".equals(prodseries) ||
	            "EG-P".equals(prodseries) ||
	            "EN".equals(prodseries) ||
	            "EPSAC - SKID".equals(prodseries) ||
	            "EPSAC - TROLLEY".equals(prodseries) ||
	            prodgroup.contains("OFSAC") ||
	            "ACCESSORIES".equals(prodsegment) ||
	            "Centrifugal".equals(prodsegment) ||
	            "Vacuum".equals(prodsegment)
	        )
	        {
	            // =========================
	            // OFSAC RULE
	            // =========================
	            if (prodgroup.contains("OFSAC"))
	            {
	                phase = "NA";
	            }

	            // =========================
	            // SPEC DATA
	            // =========================
	            String specUnit = safe(spec.get("SpecUnit"));

	            String pressureUnit = "";
	            String powerUnit = "";
	            String cfmUnit = "cfm";

	            if ("SI".equalsIgnoreCase(specUnit))
	            {
	                pressureUnit = "bar.g";
	                powerUnit = "kW";
	            }
	            else if ("Imperial".equalsIgnoreCase(specUnit))
	            {
	                pressureUnit = "psi.g";
	                powerUnit = "hp";
	            }
	            else if ("SIcumIMPERIAL".equalsIgnoreCase(specUnit))
	            {
	                pressureUnit = "psi.g";
	                powerUnit = "kW";
	            }

	            // =========================
	            // SUBSHEET PROCESSING
	            // =========================
	            StringBuilder cfm = new StringBuilder("{");
	            StringBuilder power = new StringBuilder("{");
	            StringBuilder pressure = new StringBuilder("{");

	            for (Map<String, String> sub : subs)
	            {
	                String name = safe(sub.get("name"));

	                if (!name.startsWith(tplno))
	                    continue;

	                // 🔹 CFM
	                String cfmVal = safe(sub.get("Free Air Delivery Imperial"));

	                if (prodseries.contains("INDUSTRIAL") || prodseries.contains("RAILWAY"))
	                    cfmVal = roundvalueonezero(cfmVal);
	                else
	                    cfmVal = roundvaluetwozero(cfmVal);

	                cfm.append(cfmVal).append(",");

	                // 🔹 POWER + PRESSURE
	                if ("SI".equalsIgnoreCase(specUnit))
	                {
	                    power.append(roundvaluetwozero(safe(sub.get("Main Motor Rating SI")))).append(",");
	                    pressure.append(safe(sub.get("Working Pressure SI"))).append(",");
	                }
	                else if ("Imperial".equalsIgnoreCase(specUnit))
	                {
	                    power.append(roundvaluetwozero(safe(sub.get("Main Motor Rating Imperial")))).append(",");
	                    pressure.append(safe(sub.get("Working Pressure Imperial"))).append(",");
	                }
	                else if ("SIcumIMPERIAL".equalsIgnoreCase(specUnit))
	                {
	                    power.append(roundvaluetwozero(safe(sub.get("Main Motor Rating SI")))).append(",");
	                    pressure.append(safe(sub.get("Working Pressure Imperial"))).append(",");
	                }
	            }

	            // =========================
	            // VALIDATION (AS-IS)
	            // =========================
	            if (!"ACCESSORIES".equals(prodsegment))
	            {
	                if (!cfm.toString().equals("{"))
	                {
	                    trimEnd(cfm);
	                    cfm.append("}");
	                }
	                else
	                {
	                    cfm = new StringBuilder("{}");
	                }

	                if (!power.toString().equals("{"))
	                {
	                    trimEnd(power);
	                    power.append("}");
	                }
	                else
	                {
	                    power = new StringBuilder("{}");
	                }

	                if (!pressure.toString().equals("{"))
	                {
	                    trimEnd(pressure);
	                    pressure.append("}");
	                }
	                else
	                {
	                    pressure = new StringBuilder("{}");
	                }
	            }
	            else
	            {
	                if (cfm.toString().contains(",")) trimEnd(cfm);
	                if (power.toString().contains(",")) trimEnd(power);
	                if (pressure.toString().contains(",")) trimEnd(pressure);

	                cfm.append("}");
	                power.append("}");
	                pressure.append("}");
	            }

	            // =========================
	            // FINAL MAP
	            // =========================
	            finalMap.put("TPL", tplno);
	            finalMap.put("TPL_REV", tplrev);
	            finalMap.put("TPL_DESC", tpldesc);

	            finalMap.put("PROD_GROUP", pg);
	            finalMap.put("COUNTRY", country);
	            finalMap.put("VOLTAGE", voltage);
	            finalMap.put("PHASE", phase);

	            finalMap.put("PROD_SEGMENT", prodsegment);
	            finalMap.put("PROD_SERIES", prodseries);
	            finalMap.put("COOLING_TYPE", cooling);
	            finalMap.put("FEATURE", feature);
	            finalMap.put("MODEL", model);
	            finalMap.put("PRESSURE_VARIANT", pressureVariant);
	            finalMap.put("LUB_TYPE", lubType);
	            finalMap.put("MOUNTING_TYPE", mountingType);
	            finalMap.put("DRIVE_TYPE", driveType);

	            finalMap.put("CFM", cfm.toString());
	            finalMap.put("CFM_UOM", cfmUnit);

	            finalMap.put("POWER", power.toString());
	            finalMap.put("POWER_UOM", powerUnit);

	            finalMap.put("PRESSURE", pressure.toString());
	            finalMap.put("PRESSURE_UOM", pressureUnit);

	            finalMap.put("EFF_DATE", safe(doc.get("EFF_DATE")));

	            System.out.println("===== FINAL MAP =====");
	            System.out.println(finalMap);
	            
	            // =========================
	            // DB CHECK
	            // =========================
				/*
				 * String checkSql = "SELECT 1 FROM " + ATTRIBUTE_TABLE +
				 * " WHERE tpl=? AND tpl_rev=?"; boolean exists = executeQuery(connection,
				 * checkSql, Arrays.asList(tplno, tplrev));
				 * 
				 * if (exists) { String updateSql = "UPDATE " + ATTRIBUTE_TABLE +
				 * " SET tpl_desc=?, prod_group=?, country=?, voltage=?, phase=?, " +
				 * "prod_segment=?, prod_series=?, cooling_type=?, feature_variant=?, model_variant=?, "
				 * + "pressure_variant=?, lube_type=?, mount_type=?, drive_type=?, " +
				 * "cfm=?, cfm_uom=?, power=?, power_uom=?, pressures=?, pr_uom=? " +
				 * "WHERE tpl=? AND tpl_rev=?";
				 * 
				 * executeUpdate(connection, updateSql, Arrays.asList( tpldesc, pg, country,
				 * voltage, phase, prodsegment, prodseries, cooling, feature, model,
				 * pressureVariant, lubType, mountingType, driveType, cfm.toString(), cfmUnit,
				 * power.toString(), powerUnit, pressure.toString(), pressureUnit, tplno, tplrev
				 * )); } else { String insertSql = "INSERT INTO " + ATTRIBUTE_TABLE +
				 * "(tpl, tpl_desc, prod_group, country, voltage, phase, prod_segment, prod_series, "
				 * +
				 * "cooling_type, feature_variant, model_variant, pressure_variant, lube_type, mount_type, drive_type, "
				 * + "cfm, cfm_uom, power, power_uom, pressures, pr_uom, tpl_rev) " +
				 * "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
				 * 
				 * executeUpdate(connection, insertSql, Arrays.asList( tplno, tpldesc, pg,
				 * country, voltage, phase, prodsegment, prodseries, cooling, feature, model,
				 * pressureVariant, lubType, mountingType, driveType, cfm.toString(), cfmUnit,
				 * power.toString(), powerUnit, pressure.toString(), pressureUnit, tplrev )); }
				 */
	        }      
	    }
	    catch (Exception e)
	    {
	        throw new Exception("Error in partData: " + e.getMessage());
	    }
	}
	
	@SuppressWarnings("unchecked")
	public void partDataDPSAC(Connection connection, Map mInputData) throws Exception
	{
	    Map<String, String> finalMap = new HashMap<>();

	    try
	    {
	        System.out.println("****Inside partDataDPSAC****");

	        Map<String, String> tpl = (Map<String, String>) mInputData.get("TPL_INFO");
	        Map<String, String> spec = (Map<String, String>) mInputData.get("SPEC_INFO");
	        List<Map<String, String>> subs = (List<Map<String, String>>) mInputData.get("SUBSHEET_INFO");

	        String prodgroup = safe(tpl.get("Product Group Type"));

	        // 🔥 ONLY DPSAC CONDITION (AS-IS)
	        if (prodgroup.contains("DPSAC"))
	        {
	            // =========================
	            // PRODUCT GROUP (pg)
	            // =========================
	            String pg = "";
	            if (prodgroup.contains("(") && prodgroup.contains(")"))
	            {
	                int start = prodgroup.indexOf("(");
	                int end = prodgroup.indexOf(")");
	                pg = prodgroup.substring(start + 1, end);
	            }
	            else
	            {
	                pg = prodgroup;
	            }

	            // =========================
	            // TPL DATA
	            // =========================
	            String tplno = safe(tpl.get("Search Key II"));
	            String tplrev = safe(tpl.get("revision"));
	            String tpldesc = safe(tpl.get("description"));

	            String country = safe(tpl.get("Elgi_Country"));
	            String prodsegment = safe(tpl.get("Elgi_ProductSegment"));
	            String prodseries = safe(tpl.get("Elgi_ProductSeries"));
	            String modelvariant = safe(tpl.get("Elgi_ModelVariant"));

	            // =========================
	            // SPEC DATA
	            // =========================
	            String mountingtype = safe(spec.get("SkidorTrolley"));
	            String enginemodel = safe(spec.get("EngineModel"));

	            // =========================
	            // DEFAULT VALUES
	            // =========================
	            String cfmvalue = "";
	            String cfmunit = "cfm";

	            String wpvalue = "";
	            String wpvalue_uom = "bar.g";

	            String dutycycle = "";
	            String enginemake = "";
	            String enginepower = "";
	            String enginepoweruom = "HP";

	            // =========================
	            // SUBSHEET LOOP
	            // =========================
	            for (Map<String, String> sub : subs)
	            {
	                String subsheetname = safe(sub.get("name"));

	                if (!subsheetname.startsWith(tplno))
	                    continue;

	                //  AS-IS logic
	                enginemake = safe(sub.get("Engine Make"));
	                enginepower = safe(sub.get("Nett Engine power output"));

	                cfmvalue = safe(sub.get("Maximum Free Air Delivery"));
	                wpvalue = safe(sub.get("Maximum Working Pressure"));
	                dutycycle = safe(sub.get("Duty Cycle"));
	            }

	            // =========================
	            // FINAL MAP
	            // =========================
	            finalMap.put("TPL", tplno);
	            finalMap.put("TPL_REV", tplrev);
	            finalMap.put("TPL_DESC", tpldesc);

	            finalMap.put("PROD_GROUP", pg);
	            finalMap.put("COUNTRY", country);
	            finalMap.put("PROD_SEGMENT", prodsegment);
	            finalMap.put("PROD_SERIES", prodseries);
	            finalMap.put("MODEL", modelvariant);

	            finalMap.put("MOUNTING_TYPE", mountingtype);
	            finalMap.put("ENGINE_MODEL", enginemodel);

	            finalMap.put("ENGINE_MAKE", enginemake);
	            finalMap.put("ENGINE_POWER", enginepower);
	            finalMap.put("ENGINE_POWER_UOM", enginepoweruom);

	            finalMap.put("CFM", cfmvalue);
	            finalMap.put("CFM_UOM", cfmunit);

	            finalMap.put("PRESSURE", wpvalue);
	            finalMap.put("PRESSURE_UOM", wpvalue_uom);

	            finalMap.put("DUTY_CYCLE", dutycycle);

	            System.out.println("===== DPSAC FINAL MAP =====");
	            System.out.println(finalMap);
	            
				/*
				 * String checkSql = "SELECT 1 FROM " + DPSAC_ATTRIBUTE_TABLE +
				 * " WHERE tpl=? AND tpl_rev=?"; boolean bDataExists = executeQuery(connection,
				 * checkSql, Arrays.asList(tplno, tplrev));
				 * 
				 * if (bDataExists) { String updateSql = "UPDATE " + DPSAC_ATTRIBUTE_TABLE +
				 * " SET " +
				 * "tpl_desc=?, prod_group=?, country=?, prod_segment=?, prod_series=?, model_variant=?, "
				 * +
				 * "max_wp=?, max_wp_uom=?, duty_cycle=?, mount_type=?, engine_make=?, engine_model=?, "
				 * +
				 * "engine_power=?, engine_power_uom=?, fad=?, fad_uom=?, efdate=?, exp_date=? "
				 * + "WHERE tpl=? AND tpl_rev=?";
				 * 
				 * executeUpdate(connection, updateSql, Arrays.asList( tpldesc, pg, country,
				 * prodsegment, prodseries, modelvariant, wpvalue, wpvalue_uom, dutycycle,
				 * mountingtype, enginemake, enginemodel, enginepower, enginepoweruom, cfmvalue,
				 * cfmunit, null, null, tplno, tplrev )); } else { String insertSql =
				 * "INSERT INTO " + DPSAC_ATTRIBUTE_TABLE +
				 * "(tpl, tpl_desc, prod_group, country, prod_segment, prod_series, model_variant, "
				 * + "max_wp, max_wp_uom, duty_cycle, mount_type, engine_make, engine_model, " +
				 * "engine_power, engine_power_uom, fad, fad_uom, tpl_rev, efdate, exp_date) " +
				 * "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
				 * 
				 * executeUpdate(connection, insertSql, Arrays.asList( tplno, tpldesc, pg,
				 * country, prodsegment, prodseries, modelvariant, wpvalue, wpvalue_uom,
				 * dutycycle, mountingtype, enginemake, enginemodel, enginepower,
				 * enginepoweruom, cfmvalue, cfmunit, tplrev, null, null )); }
				 */
	            
	        }
	        
	        

	        //return finalMap;
	    }
	    catch (Exception e)
	    {
	        throw new Exception("Error in partDataDPSAC: " + e.getMessage());
	    }
	}
	
	@SuppressWarnings("unchecked")
	public void partDataReceip(Connection connection, Map mInputData) throws Exception
	{
	    Map<String, String> finalMap = new HashMap<>();

	    try
	    {
	        System.out.println("****Inside partDataReceip****");

	        Map<String, String> tpl = (Map<String, String>) mInputData.get("TPL_INFO");
	        Map<String, String> spec = (Map<String, String>) mInputData.get("SPEC_INFO");
	        List<Map<String, String>> subs = (List<Map<String, String>>) mInputData.get("SUBSHEET_INFO");

	        // =========================
	        // TPL DATA
	        // =========================
	        String tplno = safe(tpl.get("Search Key II"));
	        String tplrev = safe(tpl.get("revision"));
	        String tpldesc = safe(tpl.get("description"));

	        String prodgroup = safe(tpl.get("Product Group Type"));

	        String pg = "";
	        if (prodgroup.contains("(") && prodgroup.contains(")"))
	        {
	            int start = prodgroup.indexOf("(");
	            int end = prodgroup.indexOf(")");
	            pg = prodgroup.substring(start + 1, end);
	        }
	        else
	        {
	            pg = prodgroup;
	        }

	        //  AS-IS RULE
	        if ("DP".equals(pg) || "NGC".equals(pg))
	            pg = "RAC";

	        String coolingtype = safe(tpl.get("Elgi_CoolingType"));
	        String country = safe(tpl.get("Elgi_Country"));
	        String drivetype = safe(tpl.get("Elgi_DriveType"));
	        String featurevariant = safe(tpl.get("Elgi_FeatureVariant"));
	        String lubtype = safe(tpl.get("Elgi_LubType"));
	        String modelvariant = safe(tpl.get("Elgi_ModelVariant"));
	        String mountingtype = safe(tpl.get("Elgi_MountingType"));
	        String phasevariant = safe(tpl.get("Elgi_PhaseVariant"));
	        String powervariant = safe(tpl.get("Elgi_PowerVariant"));
	        String pressurevariant = safe(tpl.get("Elgi_PressureVariant"));
	        String prodsegment = safe(tpl.get("Elgi_ProductSegment"));
	        String prodseries = safe(tpl.get("Elgi_ProductSeries"));
	        String voltage = safe(tpl.get("Elgi_VoltageVariant"));
	        String mktseg = safe(tpl.get("Elgi_MarketSegment"));
	        String locoseg = safe(tpl.get("Elgi_LocoSegment"));

	        String pressureunit = "bar.g";
	        String powerunit = "hp";
	        String cfmunit = "";

	        // =========================
	        //  MAIN CONDITION (AS-IS)
	        // =========================
	        if ("INDUSTRIAL".equals(prodseries) || "NA".equals(prodseries) || "RAILWAY".equals(prodsegment))
	        {
	            String specunit = safe(spec.get("SpecUnit"));

	            StringBuilder cfm = new StringBuilder("{");
	            StringBuilder pow = new StringBuilder("{");
	            StringBuilder wp  = new StringBuilder("{");

	            cfmunit = "cfm";

	            // =========================
	            // SUBSHEET LOOP
	            // =========================
	            for (Map<String, String> sub : subs)
	            {
	                String subsheetname = safe(sub.get("name"));

	                if (!subsheetname.startsWith(tplno))
	                    continue;

	                String cfmvalue = roundvaluetwozero(safe(sub.get("Maximum Free Air Delivery")));
	                String powvalue = roundvaluetwozero(safe(sub.get("Main Motor Rating Imperial")));
	                String wpvalue  = safe(sub.get("Maximum Working Pressure"));

	                cfm.append(cfmvalue).append(",");
	                pow.append(powvalue).append(",");
	                wp.append(wpvalue).append(",");
	            }

	            // =========================
	            // VALIDATION (AS-IS)
	            // =========================
	            if (cfm.toString().equals("{")) throw new Exception("Incorrect cfm value");
	            if (pow.toString().equals("{")) throw new Exception("Incorrect power value");
	            if (wp.toString().equals("{")) throw new Exception("Incorrect working pressure value");

	            trimEnd(cfm);
	            trimEnd(pow);
	            trimEnd(wp);

	            cfm.append("}");
	            pow.append("}");
	            wp.append("}");

	            // =========================
	            // FINAL MAP
	            // =========================
	            finalMap.put("TPL", tplno);
	            finalMap.put("TPL_REV", tplrev);
	            finalMap.put("TPL_DESC", tpldesc);

	            finalMap.put("PROD_GROUP", pg);
	            finalMap.put("COUNTRY", country);
	            finalMap.put("COOLING_TYPE", coolingtype);
	            finalMap.put("DRIVE_TYPE", drivetype);
	            finalMap.put("FEATURE", featurevariant);
	            finalMap.put("LUB_TYPE", lubtype);
	            finalMap.put("MODEL", modelvariant);
	            finalMap.put("MOUNTING_TYPE", mountingtype);
	            finalMap.put("PHASE", phasevariant);
	            finalMap.put("POWER_VARIANT", powervariant);
	            finalMap.put("PRESSURE_VARIANT", pressurevariant);
	            finalMap.put("VOLTAGE", voltage);

	            finalMap.put("PROD_SEGMENT", prodsegment);
	            finalMap.put("PROD_SERIES", prodseries);
	            finalMap.put("MKT_SEG", mktseg);
	            finalMap.put("LOCO_SEG", locoseg);

	            finalMap.put("CFM", cfm.toString());
	            finalMap.put("CFM_UOM", cfmunit);

	            finalMap.put("POWER", pow.toString());
	            finalMap.put("POWER_UOM", powerunit);

	            finalMap.put("PRESSURE", wp.toString());
	            finalMap.put("PRESSURE_UOM", pressureunit);

	            System.out.println("===== RECEIP FINAL MAP =====");
	            System.out.println(finalMap);
				/*
				 * String checkSql = "SELECT 1 FROM " + ATTRIBUTE_TABLE +
				 * " WHERE tpl=? AND tpl_rev=?"; boolean bDataExists = executeQuery(connection,
				 * checkSql, Arrays.asList(tplno, tplrev));
				 * 
				 * if (bDataExists) { String updateSql = "UPDATE " + ATTRIBUTE_TABLE + " SET " +
				 * "tpl_desc=?, prod_group=?, country=?, voltage=?, phase=?, " +
				 * "prod_segment=?, prod_series=?, cooling_type=?, feature_variant=?, model_variant=?, "
				 * +
				 * "power_variant=?, pressure_variant=?, lube_type=?, mount_type=?, drive_type=?, "
				 * +
				 * "cfm=?, cfm_uom=?, power=?, power_uom=?, mkt_seg=?, loco_seg=?, pressures=?, pr_uom=? "
				 * + "WHERE tpl=? AND tpl_rev=?";
				 * 
				 * executeUpdate(connection, updateSql, Arrays.asList( tpldesc, pg, country,
				 * voltage, phasevariant, prodsegment, prodseries, coolingtype, featurevariant,
				 * modelvariant, powervariant, pressurevariant, lubtype, mountingtype,
				 * drivetype, cfm, cfmunit, pow, powerunit, mktseg, locoseg, wp, pressureunit,
				 * tplno, tplrev )); } else { String insertSql = "INSERT INTO " +
				 * ATTRIBUTE_TABLE +
				 * "(tpl, tpl_desc, prod_group, country, voltage, phase, prod_segment, prod_series, "
				 * +
				 * "cooling_type, feature_variant, model_variant, power_variant, pressure_variant, "
				 * + "lube_type, mount_type, drive_type, cfm, cfm_uom, power, power_uom, " +
				 * "mkt_seg, loco_seg, tpl_rev, pressures, pr_uom) " +
				 * "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
				 * 
				 * executeUpdate(connection, insertSql, Arrays.asList( tplno, tpldesc, pg,
				 * country, voltage, phasevariant, prodsegment, prodseries, coolingtype,
				 * featurevariant, modelvariant, powervariant, pressurevariant, lubtype,
				 * mountingtype, drivetype, cfm, cfmunit, pow, powerunit, mktseg, locoseg,
				 * tplrev, wp, pressureunit )); }
				 */
	        }

	        //return finalMap;
	    }
	    catch (Exception e)
	    {
	        throw new Exception("Error in partDataReceip: " + e.getMessage());
	    }
	}
	
	public int executeUpdate(Connection connection, String sql, List<Object> params) throws Exception
	{
	    int rows = 0;
	    PreparedStatement ps = null;

	    try
	    {
	        ps = connection.prepareStatement(sql);

	        for (int i = 0; i < params.size(); i++)
	        {
	            ps.setObject(i + 1, params.get(i));
	        }

	        rows = ps.executeUpdate();
	    }
	    finally
	    {
	        if (ps != null)
	        {
	            try { ps.close(); } catch (Exception e) {}
	        }
	    }

	    return rows;
	}
	
	public boolean executeQuery(Connection connection, String sql, List<Object> params) throws Exception
	{
	    boolean exists = false;
	    PreparedStatement ps = null;
	    ResultSet rs = null;

	    try
	    {
	        ps = connection.prepareStatement(sql);

	        for (int i = 0; i < params.size(); i++)
	        {
	            ps.setObject(i + 1, params.get(i));
	        }

	        rs = ps.executeQuery();

	        if (rs.next())
	        {
	            exists = true;
	        }
	    }
	    finally
	    {
	        if (rs != null)
	        {
	            try { rs.close(); } catch (Exception e) {}
	        }
	        if (ps != null)
	        {
	            try { ps.close(); } catch (Exception e) {}
	        }
	    }

	    return exists;
	}
	
	@SuppressWarnings("unchecked")
	public void insertDocumentData(Connection connection, Map mInputData) throws Exception
	{
	    try
	    {
	        Map<String, String> tpl = (Map<String, String>) mInputData.get("TPL_INFO");
	        Map<String, String> doc = (Map<String, String>) mInputData.get("DOC_INFO");
	        Map<String, String> spec = (Map<String, String>) mInputData.get("SPEC_INFO");
	        JSONObject specSheetObj = (JSONObject) mInputData.get("SPEC_SHEET");

	        List<Map<String, String>> manuals =
	                (List<Map<String, String>>) mInputData.get("PRODUCT_MANUAL_DOCS");

	        String tplno = safe(tpl.get("Search Key II"));
	        String tplrev = safe(tpl.get("revision"));

	        String crdRef = safe(doc.get("CRD_REF"));
	        String crdRev = safe(doc.get("CRD_REV"));
	        String effDate = safe(doc.get("EFF_DATE"));

	        // =========================
	        // 🔹 1. PRODUCT MANUAL ROOT
	        // =========================
	        insertDocRow(connection,
	                tplno, tplrev,
	                crdRef, crdRev,
	                "Product Manual Document",
	                safe(spec.get("name")),
	                safe(spec.get("id")),
	                safe(spec.get("revision")),
	                effDate);

	        // =========================
	        // 🔹 2. CHILD DOCUMENTS
	        // =========================
	        if (manuals != null)
	        {
	            for (Map<String, String> m : manuals)
	            {
	                String docType = normalizeDocType(safe(m.get("DOC_TYPE")));

	                insertDocRow(connection,
	                        tplno, tplrev,
	                        crdRef, crdRev,
	                        docType,
	                        safe(m.get("TITLE")),
	                        safe(m.get("PHYSICAL_ID")),
	                        "",
	                        effDate);
	            }
	        }

	        // =========================
	        // 🔹 3. SPEC SHEET (USE ATTRIBUTE)
	        // =========================
	        if (specSheetObj != null)
	        {
	            JSONObject dataElements = (JSONObject) specSheetObj.get("dataelements");

	            String docType = safe((String) dataElements.get("ELGI_CA_DocumentType"));
	            docType = normalizeDocType(docType);   //  important

	            insertDocRow(connection,
	                    tplno, tplrev,
	                    crdRef, crdRev,
	                    docType,
	                    safe(spec.get("name")),
	                    safe(spec.get("id")),
	                    safe(spec.get("revision")),
	                    effDate);
	        }

	    }
	    catch (Exception e)
	    {
	        throw new Exception("Error inserting DOC table: " + e.getMessage());
	    }
	}
	
	public void insertDocRow(Connection connection,
            String tpl,
            String tplRev,
            String crdRef,
            String crdRev,
            String docType,
            String docName,
            String filePath,
            String docRev,
            String effDate) throws Exception
	{
	PreparedStatement pst = null;
	
	try
	{
	String query = "INSERT INTO DOC_TABLE " +
	    "(tpl, tpl_rev, crd_ref, crd_rev, doc_type, doc_name, file_path, doc_rev, eff_date, exp_date, lang) " +
	    "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
	
	pst = connection.prepareStatement(query);
	
	pst.setString(1, safe(tpl));
	pst.setString(2, safe(tplRev));
	pst.setString(3, safe(crdRef));
	pst.setString(4, safe(crdRev));
	pst.setString(5, safe(docType));
	pst.setString(6, safe(docName));
	pst.setString(7, safe(filePath));
	pst.setString(8, safe(docRev));
	pst.setString(9, safe(effDate));
	
	// exp_date → null for now
	pst.setNull(10, java.sql.Types.DATE);
	
	// language default
	pst.setString(11, "en");
	
	System.out.println("DOC INSERT → tpl=" + tpl + ", docType=" + docType + ", docName=" + docName);
	
	pst.executeUpdate();
	}
	catch (Exception e)
	{
	throw new Exception("Error in insertDocRow: " + e.getMessage());
	}
	finally
	{
	if (pst != null)
	{
	try { pst.close(); } catch (Exception e) {}
	}
	}
	}
	
	public String normalizeDocType(String type)
	{
	    if (type == null) return "";

	    type = type.trim();

	    if (type.equalsIgnoreCase("Spec-Sheet"))
	        return "SpecSheet";

	    return type;
	}
	
}
