/*
 * This JPO has methods to post CRD data to CRD DB
 * ELGI History***
 * 1. Added by Karthikeyan for AB Series on Nov-06-2019
 */
import java.io.*;
import java.util.*;
import java.text.*;
import java.sql.*;
import java.util.Date;
import matrix.db.*;
import matrix.util.*;

import com.matrixone.apps.domain.*;
import com.matrixone.apps.domain.util.*;
//import com.elgi.beans.javamail.*;
import com.dassault_systemes.enovia.enterprisechangemgt.common.ChangeOrder;
import java.util.List;
import com.matrixone.apps.framework.ui.UIUtil;
import com.dassault_systemes.enovia.changeaction.interfaces.IChangeAction;
import com.dassault_systemes.enovia.changeaction.interfaces.IChangeActionServices;
import com.dassault_systemes.enovia.changeaction.interfaces.IProposedChanges;
import com.dassault_systemes.enovia.changeaction.interfaces.IRealizedChange;
import com.dassault_systemes.enovia.enterprisechangemgt.util.ChangeUtil;
import com.dassault_systemes.enovia.changedependencies.factory.ChangeDependenciesFactory;
import com.dassault_systemes.enovia.changedependencies.interfaces.IChangeDependenciesServices;
import com.dassault_systemes.enovia.enterprisechange.modeler.ChangeCommon;
import com.dassault_systemes.enovia.enterprisechangemgt.common.ChangeAction;
import com.dassault_systemes.enovia.enterprisechangemgt.common.ChangeConstants;
import matrix.db.SelectConstants;
import com.matrixone.apps.domain.DomainConstants;
import com.dassault_systemes.enovia.enterprisechangemgt.admin.ECMAdmin;
import com.dassault_systemes.enovia.changeaction.factory.ChangeActionFactory;
import com.dassault_systemes.enovia.changeaction.interfaces.IECMConfigurationDataSchema;
import com.dassault_systemes.enovia.changeaction.interfaces.IChangeActionServices.Proposed;
import com.dassault_systemes.enovia.changeaction.interfaces.IOperation;
import java.util.ArrayList;
import java.util.Map.Entry;
import com.dassault_systemes.enovia.changeaction.constants.ActivitiesOperationConstants;

import com.dassault_systemes.enovia.enterprisechangemgt.util.ChangeUtil;

public class ${CLASSNAME}
{
	Context context;
	/*public final String CDOC_TABLE = "docs_test";
	public final String ATTRIBUTE_TABLE = "attribs_test";
	public final String DPSAC_ATTRIBUTE_TABLE = "dpsac_test";*/
	public final String CDOC_TABLE = "crd_docs";
	public String ATTRIBUTE_TABLE = "crd_attribs";
	public String DPSAC_ATTRIBUTE_TABLE = "dpsac1";
	public final String CDOC_HISTORY_TABLE = "crd_docs_rev_history";
    public final String crd_attribs_obsolete = "crd_attribs_obsolete";
	public final StringList slMandatoryDocsForEPSACDPSACRCD = FrameworkUtil.split("GA Document|Electrical Drawing Document|Product Manual Document", "|");
	public final StringList slMandatoryDocsForAccessories = FrameworkUtil.split("GA Document|Product Manual Document", "|");
	public final StringList slMandatoryDocsForOFSAC = FrameworkUtil.split("GA Document|Electrical drawing-Control module|Electrical drawing-Power module|Product Manual Document", "|");

	public String DETAILED_REPORT_PATH = "";

	public ${CLASSNAME} (Context context, String[] args) throws Exception
	{
	}

	/* Main method to call to post CRD data c-doc database
	 * @param context
	 * @param args[0] holds ECO id
	 *
	 * @return holds 0 or 1
	                 0 - Success
	                 1 - Failed
	 */
	public int doPostCRD(Context context, String args[])throws Exception
	{
		this.context=context;
		System.out.println("START====");
		int iResult = 0;
		String strECOID = args[0];
		Connection connection = null;
		try {
			ContextUtil.pushContext(context);
			String sECOName = args[1];
			// Get Detailed Report Path
			System.out.println("sECOName===="+sECOName);
			DETAILED_REPORT_PATH = getDetailedReportPath(context, sECOName);
			Map mECOData = getChangeData(context, strECOID);
			System.out.println("mECOData ===>"+mECOData.toString());
			writeToFile(DETAILED_REPORT_PATH, "Post To CDoc DataBase", false);
			// Defining Connection To CRD DB
			writeToFile(DETAILED_REPORT_PATH, "Defining Connection To CRD DB", true);
			Class.forName("org.postgresql.Driver");
			connection = DriverManager.getConnection("jdbc:postgresql://192.168.221.68:5432/crd", "plm","crd247");//ToDO
			writeToFile(DETAILED_REPORT_PATH, "Connection To CRD DB Successs", true);
			connection.setAutoCommit(false);
			//System.out.println("Connection To CRD DB Successs");
			writeToFile(DETAILED_REPORT_PATH, "Getting Change Data", true);
			
			// get eco data
				//System.out.println("getChangeBefore...");
			//Map mECOData = getChangeData(context, strECOID);
			//System.out.println("mECOData=="+mECOData);
			//String sECOName = (String) mECOData.get("name");
			// Post CRD Document
			writeToFile(DETAILED_REPORT_PATH, "Posting CRD to CRD", true);
			Map mResult = doPostCRDtoCRD(context, connection, mECOData);
			iResult = (Integer)mResult.get("action");
			System.out.println("iResult=="+iResult);
			if(iResult == 1)
			{
				writeToFile(DETAILED_REPORT_PATH, "Failed to Post CRD", true);
				sendMail("Post CRD to CDOC DataBase for ECO "+sECOName, (String)mResult.get("message"));
				return iResult;
			}
			String sCRDPosting = (String)mResult.get("Posting Flag");
			// Post SpecSheet Data
			writeToFile(DETAILED_REPORT_PATH, "Posting SpecSheet to CRD", true);
			mResult = doPostSpecSheetToCRD(context, mECOData, connection);
			iResult = (Integer)mResult.get("action");
			//System.out.println("iResult=="+iResult);
			if(iResult == 1)
			{
				writeToFile(DETAILED_REPORT_PATH, "Failed to Post SpecSheet", true);
				sendMail("Post SpecSheet to CDOC DataBase for ECO "+sECOName, (String)mResult.get("message"));
				return iResult;
			}
			String sSpecSheetPosting = (String)mResult.get("Posting Flag");
			// Post CDocs Data
			writeToFile(DETAILED_REPORT_PATH, "Posting Documents to CRD", true);
			mResult = doPostCDocsToCRD(context, mECOData, connection);
			iResult = (Integer)mResult.get("action");
			System.out.println("iResult=="+iResult);
			if(iResult == 1)
			{
				writeToFile(DETAILED_REPORT_PATH, "Failed to Post Documents", true);
				sendMail("Post Documents to CDOC DataBase for ECO "+sECOName, (String)mResult.get("message"));
				return iResult;
			}
			String sCRDDocPosting = (String)mResult.get("Posting Flag");
			// Success Mail
			if ("Posted".equals(sCRDPosting) || "Posted".equals(sSpecSheetPosting) || "Posted".equals(sCRDDocPosting))
			{
				sendMail("Post to CDOC DataBase for ECO "+sECOName, "Successfully Posted");
				//MqlUtil.mqlCommand(context,"$1","notice See Detailed Report:"+DETAILED_REPORT_PATH);//upgraded to 2020x
				${CLASS:emxContextUtil}.mqlNotice(context, "See Detailed Report:"+DETAILED_REPORT_PATH);
			}
		}
		catch (ClassNotFoundException ex)
		{
			iResult=1;
			//MqlUtil.mqlCommand(context,"notice Failed to load driver $1:",ex.getMessage());//upgraded to 2020x
			${CLASS:emxContextUtil}.mqlNotice(context,"Failed to load driver :"+ex.getMessage());
		}
		catch(SQLException ex)
		{
			iResult=1;
			//MqlUtil.mqlCommand(context,"notice Failed to connect to CRD DataBase $1:",ex.getMessage());//upgraded to 2020x
			${CLASS:emxContextUtil}.mqlNotice(context,"Failed to connect to CRD DataBase :"+ex.getMessage());
		}
		catch(Exception ex)
		{
			iResult=1;
			//MqlUtil.mqlCommand(context,"notice Failed to Post CRD:$1",ex.getMessage());//upgraded to 2020x
			${CLASS:emxContextUtil}.mqlNotice(context,"Failed to Post CRD:"+ex.getMessage());
			ex.printStackTrace();
		}
		finally
		{
			try
			{
				if (connection != null && !connection.isClosed())
				{
					connection.setAutoCommit(true);
					connection.close();
					writeToFile(DETAILED_REPORT_PATH, "Close Connection To CRD DB Successs", true);
				}
				ContextUtil.popContext(context);
			}
			catch(Exception ex)
			{
				//MqlUtil.mqlCommand(context,"notice Error while closing connection to CRD DB $1:",ex.getMessage());
				${CLASS:emxContextUtil}.mqlNotice(context,"Error while closing connection to CRD DB :"+ex.getMessage());
			}
		}
		//${CLASS:emxContextUtil}.mqlNotice(context,"iResult :"+iResult);
		return iResult;
	}

	/* get eco data
	 * @param context object
	 * @param strECOID holds ECO oid
	 *
	 * @return Map holds ECO Data
	 */
	public Map getChangeData(Context context, String strECOID) throws Exception
	{
		try {
			System.out.println("Inside getChangeDate - Start");
			DomainObject doECO = DomainObject.newInstance(context, strECOID);
			StringList objectSelects = new StringList(4);
			objectSelects.addElement("name");
			objectSelects.addElement("current");
			objectSelects.addElement("attribute[ELGI_CRDPostingFlag]");
			objectSelects.addElement("attribute[ELGI_SpecSheetPostingFlag]");
			objectSelects.addElement("attribute[ELGI_CRDDocPostingFlag]");
			//objectSelects.addElement("from[ECO Change Request Input].to.name");
			objectSelects.addElement("to[Change Order].from.name");
			objectSelects.addElement("to[Change Order].from.attribute[Effectivity Date]");
			Map mECOData = doECO.getInfo(context,objectSelects);
			mECOData.put("id", strECOID);
			// Format remarks
			//Commented  and  added by Sathish - Starts
			//String sECRName = (String) mECOData.get("from[ECO Change Request Input].to.name");
			String sECRName = (String) mECOData.get("to[Change Order].from.name");
			//Commented  and  added by Sathish - Ends
			String sECOName = (String) mECOData.get("name");
			System.out.println("ECO: "+sECOName);
			System.out.println("ECR: "+sECRName);
			writeToFile(DETAILED_REPORT_PATH, "ECO: "+sECOName, true);
			writeToFile(DETAILED_REPORT_PATH, "ECR: "+sECRName, true);
			java.util.Date currentDate = new java.util.Date();
			DateFormat df = DateFormat.getInstance();
			String sRemarks = "";
			if(sECRName != null)
			{
				sRemarks = "thru crd trigger-"+sECRName+"@"+df.format(currentDate);
			}
			else
			{
				sRemarks = "thru crd trigger-"+sECOName+"@"+df.format(currentDate);
			}
			mECOData.put("Remarks", sRemarks);
			// get previous day effectivity date
			if(sECRName != null)
			{
				String sECREffectivityDate = (String)mECOData.get("to[Change Order].from.attribute[Effectivity Date]");
				writeToFile(DETAILED_REPORT_PATH, "Effectivity Date: "+sECREffectivityDate, true);
				String sDayBeforeEffectivityDate = getDayBeforeEffectivityDate(sECREffectivityDate);
				writeToFile(DETAILED_REPORT_PATH, "DayBeforeEffectiveDate "+sDayBeforeEffectivityDate, true);
				mECOData.put("DayBeforeEffectiveDate", sDayBeforeEffectivityDate);
				System.out.println("Effectivity Date ==>"+sECREffectivityDate);
				System.out.println("DayBeforeEffectiveDate ==>"+sDayBeforeEffectivityDate);
			}
			//System.out.println("mECOData=="+mECOData);
			
			
			System.out.println("Inside getChangeDate - End");
			return mECOData;
		}
		catch (Exception e)
		{
			throw new Exception("Error getting ECO Data:"+e.getMessage());
		}
	}

	public String getDetailedReportPath(Context context, String sECOName) throws Exception
	{
		//String sWorkspacePath = context.createWorkspace();
		String sWorkspacePath = "/home/plmadmin/Sathish/CRDLogs/";
		String sFileName = sECOName+"_PostCRD_Detailed_Processing_Report.xls";
		String sReportFilePath = sWorkspacePath+"/"+sFileName;
		return sReportFilePath;
	}

	/* Post Affected CRD Documents Strucutre to C-DOC DataBase
	 * @param context object
	 * @param mECOData holds ECO data
	 * @param connection holds C-DOC DB connection
	 * @param slProcessedAttribsDataOids holds updated Attribs data OIDs
	 * @param slProcessedDocsDataOids holds updated Docs data OIDs
	 *
	 * @return Status Map
	 */
	public Map doPostCRDtoCRD(Context context, Connection connection, Map mECOData) throws Exception
	{
		try {
			int iResult = 0;
			String sErrorMessage = "";
			Map mStatus = new HashMap();
			mStatus.put("action", iResult);
			String strCRDPostingFlag = (String)mECOData.get("attribute[ELGI_CRDPostingFlag]");
			//System.out.println("strCRDPostingFlag:::"+strCRDPostingFlag);
			// Already Posted - Skip
			if("Posted".equals(strCRDPostingFlag))
			{
				writeToFile(DETAILED_REPORT_PATH, "Skip Posting CRD to CRD - Already Posted", true);
				return mStatus;
			}
			String strECOID = (String) mECOData.get("id");
			//System.out.println("strECOID:::"+strECOID);
			DomainObject doECO = DomainObject.newInstance(context, strECOID);
			StringList objectSelects = new StringList();
			objectSelects.addElement("id");
			objectSelects.addElement("name");
			objectSelects.addElement("revision");
			objectSelects.addElement("current");
			objectSelects.addElement("previous.name");
			objectSelects.addElement("previous.revision");
			// Get Affected CRD objects (Requested Change is For Release)
			//System.out.println("Before getCORelatedRealizedChanges....");
			MapList mlRealizedChanges = getCORelatedRealizedChanges(context,strECOID);
			MapList mlCRDs = typeFilterRealizedChanges(context,mlRealizedChanges,"CRD");
			//System.out.println("mlCRDs...."+mlCRDs);
			//MapList mlCRDs = doECO.getRelatedObjects(context, "Affected Item,New Part / Part Revision", "CRD", objectSelects, null, false, true, (short)1, "", "attribute[Requested Change]=='For Release'",0);
			System.out.println("CRD SIZE LIST ="+mlCRDs.size());
			if(mlCRDs.size()>0)
			{
				sErrorMessage = "Failed to post. Following are the error details:\n<table border=1 align=left><tr><th>CRD Number</th><th>CRD Revision</th><th>Error Message</th></tr>";
				// Iterate and update each CRD data
				Iterator itr = mlCRDs.iterator();
				while(itr.hasNext())
				{
					Map mCRDData = (Map)itr.next();
					writeToFile(DETAILED_REPORT_PATH, "Processing CRD:"+(String) mCRDData.get("name"), true);
					Map mInputData = new HashMap();
					mInputData.put("CRD Data", mCRDData);
					mInputData.put("Change Data", mECOData);
					try
					{
						// post crd
						updateCRDData(context, connection, mInputData);
					}
					catch (Exception ex)
					{
						// capture error message
						iResult = 1;
						sErrorMessage = sErrorMessage + "<tr><td>"+(String) mCRDData.get("name")+"</td><td>"+(String) mCRDData.get("revision")+"</td><td>"+ex.getMessage()+"</td></tr>";
					}
				}
				if(iResult==0) // Success - commit db
				{
					connection.commit();
					try
					{
						ContextUtil.pushContext(context);
						// update flag
						doECO.setAttributeValue(context, "ELGI_CRDPostingFlag", "Posted");
						mStatus.put("Posting Flag", "Posted");
					}
					finally
					{
						ContextUtil.popContext(context);
					}
					sErrorMessage = sErrorMessage + "<tr><td colspan=\"3\">Post CRD Successfull</td></tr>";
				}
				else // Fail - rollback db
				{
					connection.rollback();
				}
				sErrorMessage = sErrorMessage + "</table>";
			}
			
			mStatus.put("action", iResult);
			mStatus.put("message", sErrorMessage);
			return mStatus;
		}
		catch (Exception e)
		{
			throw new Exception("Error in doPostCRDtoCRD :"+e.getMessage());
		}
	}

	/* Post CRD Document Strucutre to C-DOC DataBase
	 * @param context object
	 * @param mInputData holds data required to post crd
	 * @param connection holds C-DOC DB connection
	 */
	public void updateCRDData(Context context, Connection connection, Map mInputData) throws Exception
	{
		System.out.println("start  of updateCRDData...");
		// Validate CRD Document Structure Data
		writeToFile(DETAILED_REPORT_PATH, "Validating CRD Data", true);
		//System.out.println("start  of validateCRDData...");
		validateCRDData(context, mInputData);
		// Update attribute db
			//System.out.println("start  of writeToFile...");
		writeToFile(DETAILED_REPORT_PATH, "Updating Attribute Data", true);
		//System.out.println("start  of updateCRDAttr...");
		updateCRDAttr(connection, mInputData);
		// Update cdoc structure into cdoc db
		System.out.println("start  of writeToFile2...");
		writeToFile(DETAILED_REPORT_PATH, "Updating Document Structure Data", true);
		System.out.println("start  of updateDocumentStructure...");
		updateDocumentStructure(connection, mInputData);//TODO
		System.out.println("start  of writeToFile3...");
		writeToFile(DETAILED_REPORT_PATH, "Updating SpecSheet Data", true);
		System.out.println("start  of updateSpecSheet...");
		updateSpecSheet(connection, mInputData);
		System.out.println("start  of writeToFile4...");
		// Expire previous crd (Update expiry date)
		writeToFile(DETAILED_REPORT_PATH, "Expiring Previous CRD Data", true);
		System.out.println("start  of expirePreviousRevCRD...");
		expirePreviousRevCRD(mInputData, connection);
		System.out.println("end  of writeToFile...");
	}

	/* Post CRD Document Strucutre to C-DOC DataBase
	 * @param context object
	 * @param mInputData holds data required to post crd
	 */
	public void validateCRDData(Context context, Map mInputData) throws Exception
	{
		try {
			Map mCRDData = (Map) mInputData.get("CRD Data");
			String sCurrentState = (String) mCRDData.get("current");
			// check for crd state
			if(!"Release".equals(sCurrentState))
			{
				throw new Exception ("CRD not in Release state");
			}
			// check for TPL connection
			String sCRDOid = (String) mCRDData.get("id");
			MapList mlTPLs = getTPLData(context, sCRDOid);
			if(mlTPLs.size() == 0)
			{
				throw new Exception ("CRD not connected to TPL or not connected to latest TPL");
			}
			if (mlTPLs.size() > 1)
			{
				throw new Exception ("CRD connected to multiple TPLs");
			}
			Map mTPLData = (Map) mlTPLs.get(0);
			sCurrentState = (String) mTPLData.get("current");
			String sName = (String) mTPLData.get("name");
			// Check for TPL State
			if (!"Release".equals(sCurrentState))
			{
				throw new Exception ("Related TPL "+sName+" not in Release state");
			}
			// check for SpecSheet
			String sTPLOid = (String) mTPLData.get("id");
			MapList mlSpecSheets = getSpecSheetData(context, sTPLOid);
			if(mlSpecSheets.size() == 0)
			{
				throw new Exception ("TPL not connected to SpecSheet or not connected to latest SpecSheet");
			}
			if (mlSpecSheets.size() > 1)
			{
				throw new Exception ("TPL connected to multiple SpecSheet");
			}
			Map mSpecSheetData = (Map) mlSpecSheets.get(0);
			String sSpecSheetOid = (String)mSpecSheetData.get("id");
			sCurrentState = (String) mSpecSheetData.get("current");
			sName = (String) mSpecSheetData.get("name");
			//Commented by Karthikeyan on 11/15/2019 - start
			// Check for SpecSheet State
			/*if (!"Distribute".equals(sCurrentState))
			{
				throw new Exception ("Related SpecSheet "+sName+" not in Distribute state");
			}*/
			//Commented by Karthikeyan on 11/15/2019 - End
			// check for cagi file
			checkForCAGIDataSheet(mSpecSheetData);
			// check for SubSheet
			MapList mlSubSheets = getSubSheetData(context, sSpecSheetOid);
			// Check for SubSheet
			if(mlSubSheets.size() == 0)
			{
				throw new Exception ("SubSheet is missing for the SpecSheet "+sName);
			}
			// Check for CRD Document Structure Documents is latest revision or not
			Map mDocumentStrucuture = getDocumentStructure(context, sCRDOid);
			String sNotReleasedDocNames = (String) mDocumentStrucuture.get("Documents Not Released In Structure");
			String sNotLatestDocNames = (String) mDocumentStrucuture.get("Documents Not Latest In Structure");
			//Commented and Added by Karthikeyan on 11/15/2019 - Start
			//if(!"".equals(sNotReleasedDocNames) || !"".equals(sNotLatestDocNames))
			if(!"".equals(sNotLatestDocNames))
			//Commented and Added by Karthikeyan on 11/15/2019 - End
			{
				String sErrorMessage = "";
				//Commented by Karthikeyan on 11/15/2019 - Start
				/*if (!"".equals(sNotReleasedDocNames))
				{
					sErrorMessage = "Following Documents in Document Structure are not Released:"+sNotReleasedDocNames;
				}*/
				//Commented by Karthikeyan on 11/15/2019 - End
				if (!"".equals(sNotLatestDocNames))
				{
					if ("".equals(sErrorMessage))
						sErrorMessage = "Following Documents in Document Structure are not Latest Revision:"+sNotLatestDocNames;
					else
						sErrorMessage = sErrorMessage + "\n" +"Following Documents in Document Structure are not Latest Revision:"+sNotLatestDocNames;
				}
				throw new Exception (sErrorMessage);
			}
			MapList mlCDocStructure = (MapList) mDocumentStrucuture.get("Document Structure");
			checkForManadatoryDocsInStructure(mlCDocStructure, mTPLData);
			mInputData.put("TPL Data", mTPLData);
			mInputData.put("SpecSheet Data", mSpecSheetData);
			mInputData.put("SubSheet Data", mlSubSheets);
			mInputData.put("Document Structure Data", mlCDocStructure);
		}
		catch (Exception e)
		{
			throw new Exception("Error validating data:"+e.getMessage());
		}
	}

	/* Post Attribute Data
	 * @param mInputData holds data required to post crd
	 * @param connection hlds connection to db
	 */
	public void updateCRDAttr(Connection connection, Map mInputData) throws Exception
	{
		try {
			Map mTPLData = (Map) mInputData.get("TPL Data");
			String partid = (String) mTPLData.get("id");
			String tplno = (String) mTPLData.get("attribute[Search Key II]");
			String tplrev = (String) mTPLData.get("revision");
			String prodsegment = (String) mTPLData.get("attribute[Elgi_ProductSegment]");
			String productseries = (String) mTPLData.get("attribute[Elgi_ProductSeries]");
			String productgrouptype = (String) mTPLData.get("attribute[Product Group Type]");
			if((prodsegment.contains("ELECTRIC POWERED ROTARY SCREW") && productgrouptype.contains("EPSAC")) || productgrouptype.contains("OFSAC") || prodsegment.contains("ACCESSORIES") || prodsegment.contains("Centrifugal")||prodsegment.contains("Vacuum"))
			{
				partData(connection, mInputData);
			}
			else if(prodsegment.contains("DIESEL POWERED ROTARY SCREW") && productgrouptype.contains("DPSAC"))
			{
				partDataDPSAC(connection, mInputData);
			}
			else if(prodsegment.contains("DIESEL POWERED ROTARY SCREW") && productgrouptype.contains("EPSAC"))
			{
				partData(connection, mInputData);
			}
			else if((prodsegment.contains("RECIPROCATING") && productseries.contains("INDUSTRIAL"))||prodsegment.contains("RAILWAY"))
			{
				partDataReceip(connection, mInputData);
			}
			else
			{
				throw new Exception("Failed to update attribute db, Invalid Product Series");
			}
		}
		catch(Exception ex)
		{
			ex.printStackTrace();
			throw new Exception("Error updating attribute data:"+ex.getMessage());
		}
	}

	/* Post Document Strucutre to C-DOC DataBase
	 * @param mInputData holds data required to post crd
	 * @param connection hlds connection to db
	 */
	public void updateDocumentStructure(Connection connection, Map mInputData) throws Exception
	{
		MapList mlCDocStructure = (MapList) mInputData.get("Document Structure Data");
		Iterator itr = mlCDocStructure.iterator();
		Map objMap = null;
		while(itr.hasNext())
		{
			objMap = (Map)itr.next();
			// update document to DB
			updateCDoc(connection, mInputData, objMap);
		}
	}

	/* Post SpecSheet Data
	 * @param mInputData holds data required to post crd
	 * @param connection hlds connection to db
	 */
	public void updateSpecSheet(Connection connection, Map mInputData) throws Exception
	{
		try {
			boolean bCAGIRequired = false;
			//System.out.println("mInputData:::"+mInputData);
			Map mSpecSheetData = (Map) mInputData.get("SpecSheet Data");
			String voltage = (String)mSpecSheetData.get("attribute[Voltage]");
			String freq = (String)mSpecSheetData.get("attribute[Freq]");
			String sName = (String)mSpecSheetData.get("name");
			System.out.println("mSpecSheetData==="+mSpecSheetData);
			// check cagi documents required
			String strProductModel=(String)mSpecSheetData.get("attribute[ProductModels]");
			System.out.println("strProductModel==="+strProductModel+voltage);
			if(voltage.equals("200V")&&strProductModel.equals("EG37"))
			{
				bCAGIRequired=true;
			}
			if(("208-230/460V".equals(voltage) || "230V/460V".equals(voltage) || "208V".equals(voltage) || "230V".equals(voltage) || "460V".equals(voltage) || "575V".equals(voltage)) && "60HZ".equals(freq))
			{
				bCAGIRequired = true;
			}
			if(strProductModel.startsWith("AB"))
			{
				bCAGIRequired=false;
			}

			convertValuesToStringList(mSpecSheetData, "format.file.format");
			convertValuesToStringList(mSpecSheetData, "format.file.name");
			convertValuesToStringList(mSpecSheetData, "format.file.capturedfile");
			StringList formatlist = (StringList)mSpecSheetData.get("format.file.format");
			StringList filepathlist = (StringList)mSpecSheetData.get("format.file.name");
			StringList capturedfilepathlist = (StringList)mSpecSheetData.get("format.file.capturedfile");
			StringList slFilteredMktgFiles = new StringList();//Modified by ELGI
			StringList slFilteredCAGIFiles = new StringList(); 
			StringList slFilteredFormat = new StringList();
			StringList slFilteredCAGIFormat = new StringList();
			StringList slFilteredMktgFileCapturedFilePaths = new StringList();//TODO
			StringList slFilteredCAGIFileCapturedFilePaths = new StringList();
			writeToFile(DETAILED_REPORT_PATH, "formatlist: "+formatlist, true);
			writeToFile(DETAILED_REPORT_PATH, "filepathlist: "+filepathlist, true);
			writeToFile(DETAILED_REPORT_PATH, "capturedfilepathlist: "+capturedfilepathlist, true);
			for (int i=0,j=formatlist.size(); i<j; i++)
			{
				String sFormat = (String) formatlist.get(i);
				String sFileName = (String) filepathlist.get(i);
				//if (slAllowedFormats.contains(sFormat) && (("mktg".equals(sFormat) && !sFileName.contains("CU")) || ("generic".equals(sFormat) && sFileName.contains("CU"))))
				if ("mktg".equals(sFormat) && !sFileName.contains("CU"))
				{
					if(slFilteredMktgFiles == null)
					{
						slFilteredMktgFiles = new StringList();
						slFilteredFormat = new StringList();
						slFilteredMktgFileCapturedFilePaths = new StringList();
					}
					System.out.println("mktg::::sFormat:::::::::::"+sFormat);
					System.out.println("mktg::::slFilteredMktgFiles:::::::::::"+slFilteredMktgFiles);
					slFilteredMktgFiles.add(sName);
					slFilteredFormat.add(sFormat);
					slFilteredMktgFileCapturedFilePaths.add((String) capturedfilepathlist.get(i));
				}
              writeToFile(DETAILED_REPORT_PATH, "bCAGIRequired: "+bCAGIRequired+" sFormat "+sFormat+" sFileName "+sFileName, true);
				if (bCAGIRequired && "generic".equals(sFormat) && sFileName.contains("CU"))
				{
					if(slFilteredCAGIFiles == null)
					{
						slFilteredCAGIFiles = new StringList();
						slFilteredCAGIFileCapturedFilePaths = new StringList();
						slFilteredCAGIFormat = new StringList();
					}
					slFilteredCAGIFiles.add(sName+"CU");
					slFilteredCAGIFormat.add(sFormat);
					slFilteredCAGIFileCapturedFilePaths.add((String) capturedfilepathlist.get(i));
				}
			}
			//System.out.println("slFilteredMktgFiles==="+slFilteredMktgFiles);
			mSpecSheetData.put("attribute[Sequence]", "1");
			//System.out.println("slFilteredMktgFiles==="+slFilteredMktgFiles);
			mSpecSheetData.put("format.file.name", slFilteredMktgFiles);
			mSpecSheetData.put("format.file.format",slFilteredFormat);
			mSpecSheetData.put("format.file.capturedfile", slFilteredMktgFileCapturedFilePaths);
			
			writeToFile(DETAILED_REPORT_PATH, "624444444slFilteredFormat: "+slFilteredFormat, true);
			writeToFile(DETAILED_REPORT_PATH, "624444444slFilteredMktgFiles: "+slFilteredMktgFiles, true);
			writeToFile(DETAILED_REPORT_PATH, "624444444slFilteredMktgFileCapturedFilePaths: "+slFilteredMktgFileCapturedFilePaths, true);
			writeToFile(DETAILED_REPORT_PATH, "624444444slFilteredCAGIFiles: "+slFilteredCAGIFiles, true);
			//System.out.println("slFilteredMktgFiles:::"+slFilteredMktgFiles);
			if(slFilteredMktgFiles != null || slFilteredCAGIFiles != null)
			{
				//System.out.println("slFilteredMktgFiles:::inside if");
				if(slFilteredMktgFiles != null)
				{
					// update document data
					writeToFile(DETAILED_REPORT_PATH, "mSpecSheetData: "+mSpecSheetData, true);
					updateCDoc(connection, mInputData, mSpecSheetData);
				}
				if(bCAGIRequired && slFilteredCAGIFiles != null)
				{
					String sActualType = (String)mSpecSheetData.get("type");
					mSpecSheetData.put("type", "CAGI Data Sheet");
					mSpecSheetData.put("format.file.name", slFilteredCAGIFiles);
					mSpecSheetData.put("format.file.format", slFilteredCAGIFormat);	
					mSpecSheetData.put("format.file.capturedfile", slFilteredCAGIFileCapturedFilePaths);
					// update document data
					writeToFile(DETAILED_REPORT_PATH, "else part line 647 slFilteredCAGIFiles : "+slFilteredCAGIFiles, true);	
					writeToFile(DETAILED_REPORT_PATH, "else part line 647 slFilteredCAGIFormat : "+slFilteredCAGIFormat, true);	
					writeToFile(DETAILED_REPORT_PATH, "else part line 647 slFilteredCAGIFileCapturedFilePaths : "+slFilteredCAGIFileCapturedFilePaths, true);	
					updateCDoc(connection, mInputData, mSpecSheetData);
					mInputData.put("Document Data", mSpecSheetData);
					expirePreviousRevDocument(mInputData, connection);
					mSpecSheetData.put("type",sActualType);
				}
			}
			else
			{
			writeToFile(DETAILED_REPORT_PATH, "else part line 655 expirePreviousRevDocument : ", true);	
				// update document data
				//System.out.println("inside SpecSheet Else...."+mSpecSheetData);
				updateCDoc(connection, mInputData, mSpecSheetData);
			}
			writeToFile(DETAILED_REPORT_PATH, "else part line 655 filepathlist : "+filepathlist, true);	
			writeToFile(DETAILED_REPORT_PATH, "else part line 655 formatlist : "+formatlist, true);	
			writeToFile(DETAILED_REPORT_PATH, "else part line 655 capturedfilepathlist : "+capturedfilepathlist, true);	
			mSpecSheetData.put("format.file.name", filepathlist);
			mSpecSheetData.put("format.file.format", formatlist);
			mSpecSheetData.put("format.file.capturedfile", capturedfilepathlist);
		}
		catch(Exception ex)
		{
			ex.printStackTrace();
			throw new Exception("Error posting SpecSheet data:"+ex.getMessage());
		}
	}

	/* Expire previous Revision CRD Data in DB
	 * @param mInputData holds crd data
	 * @param connection hlds connection to db
	 */
	public void expirePreviousRevCRD(Map mInputData, Connection connection) throws Exception
	{
		//System.out.println("mInputData::::"+mInputData);
		Map mCRDData = (Map) mInputData.get("CRD Data");
		String crdref = (String) mCRDData.get("previous.name");
		String prevrevi = (String) mCRDData.get("previous.revision");
		writeToFile(DETAILED_REPORT_PATH, "IN EXPIRY PREV NAME"+crdref+" PREV REV:"+prevrevi, true);
		if(prevrevi != null && !"".equals(prevrevi))
		{
			Map mChangeData = (Map) mInputData.get("Change Data");
			// set previous date of Effectivity date as expiry date to previous reviison
			String sDayBeforeEffectivityDate = (String)mChangeData.get("DayBeforeEffectiveDate");
			writeToFile(DETAILED_REPORT_PATH, "Expire CRD Data: crdref:"+crdref+" crdprevrev:"+prevrevi+"PREV EXP DATE"+sDayBeforeEffectivityDate, true);
			String query="update "+CDOC_TABLE+" set exp_date ='"+sDayBeforeEffectivityDate+"' where crd_ref like '%"+crdref+"%' and crd_rev like '%"+prevrevi+"%' and (exp_date IS NULL or exp_date='"+sDayBeforeEffectivityDate+"')";
			int iRowsAffected = executeUpdate(connection, query);
			writeToFile(DETAILED_REPORT_PATH, "Expire CRD Data: crdref:"+crdref+" iRowsAffected:"+iRowsAffected, true);
			if (iRowsAffected == 0)
			{
				// Not required to stop if prev rev data missing in db
				//throw new Exception("Missing Previous Revision Data in CDoc DB");
			}
		}
	}

	/* Get TPL Data
	 * @param context
	 * @param sCRDOid holds CRD oid
	 *
	 * @return MapList holds TPL data
	 */
	public MapList getTPLData(Context context, String sCRDOid) throws Exception
	{
		try {
			DomainObject doCRD = DomainObject.newInstance(context, sCRDOid);
			StringList objectSelects = new StringList();
			objectSelects.add("id");
			objectSelects.add("name");
			objectSelects.add("revision");
			objectSelects.add("current");
			objectSelects.add("description");
			objectSelects.add("attribute[Search Key II]");
			objectSelects.add("attribute[Product Group Type]");
			objectSelects.add("attribute[Elgi_ProductSegment]");
			objectSelects.add("attribute[Elgi_ProductSeries]");
			objectSelects.add("attribute[Elgi_CoolingType]");
			objectSelects.add("attribute[Elgi_Country]");
			objectSelects.add("attribute[Elgi_DriveType]");
			objectSelects.add("attribute[Elgi_FeatureVariant]");
			objectSelects.add("attribute[Elgi_LubType]");
			objectSelects.add("attribute[Elgi_ModelVariant]");
			objectSelects.add("attribute[Elgi_MountingType]");
			objectSelects.add("attribute[Elgi_PhaseVariant]");
			objectSelects.add("attribute[Elgi_PowerVariant]");
			objectSelects.add("attribute[Elgi_PressureVariant]");
			objectSelects.add("attribute[Elgi_VoltageVariant]");
			objectSelects.add("attribute[Elgi_MarketSegment]");
			objectSelects.add("attribute[Elgi_LocoSegment]");
			MapList mlTPLs = doCRD.getRelatedObjects(context, "ELGI_CR Document", "*", objectSelects, null, true, false, (short) 1, "revision==last", "", 0);

			return mlTPLs;
		}
		catch(Exception e)
		{
			throw new Exception("Error getting TPL Data:"+e.getMessage());
		}
	}

	/* Get SpecSheet Data
	 * @param context
	 * @param sTPLOid holds TPL oid
	 *
	 * @return MapList holds SpecSheet data
	 */
	public MapList getSpecSheetData(Context context, String sTPLOid) throws Exception
	{
		try
		{
			StringList objectSelects = new StringList();
			objectSelects.add("id");
			objectSelects.add("name");
			objectSelects.add("type");
			objectSelects.add("revision");
			objectSelects.add("current");
			objectSelects.add("latest");
			objectSelects.add("description");
			objectSelects.add("attribute[SpecUnit]");
			objectSelects.add("attribute[EngineModel]");
			objectSelects.add("attribute[SkidorTrolley]");
			objectSelects.add("attribute[Voltage]");
			objectSelects.add("attribute[Freq]");
			objectSelects.add("format.file.format");
			objectSelects.add("format.file.name");
			objectSelects.add("format.file.capturedfile");
			objectSelects.add("attribute[ProductModels]");
			objectSelects.add("attribute[OFSACProductType]");
			DomainConstants.MULTI_VALUE_LIST.add("format.file.format");
			DomainConstants.MULTI_VALUE_LIST.add("format.file.capturedfile");
			DomainObject doTPL = DomainObject.newInstance(context, sTPLOid);
			MapList mlSpecSheets = doTPL.getRelatedObjects(context, "SpecSheetTPL", "*", objectSelects, null, true, false, (short) 1, "revision==last", "", 0);
			DomainConstants.MULTI_VALUE_LIST.remove("format.file.format");
			DomainConstants.MULTI_VALUE_LIST.remove("format.file.capturedfile");

			return mlSpecSheets;
		}
		catch (Exception e)
		{
			throw new Exception("Error getting SpecSheet Data:"+e.getMessage());
		}
	}

	/* Get SubSheet Data
	 * @param context
	 * @param sSpecSheetOid holds SpecSheet oid
	 *
	 * @return MapList holds list of SubSheet data
	 */
	public MapList getSubSheetData(Context context, String sSpecSheetOid) throws Exception
	{
		try {
			StringList objectSelects = new StringList();
			objectSelects.add("id");
			objectSelects.add("name");
			objectSelects.add("attribute[Working Pressure Imperial]");
			objectSelects.add("attribute[Main Motor Rating Imperial]");
			objectSelects.add("attribute[Working Pressure SI]");
			objectSelects.add("attribute[Main Motor Rating SI]");
			objectSelects.add("attribute[Free Air Delivery Imperial]");
			objectSelects.add("attribute[Nett Engine power output]");
			objectSelects.add("attribute[Engine Make]");
			objectSelects.add("attribute[Maximum Free Air Delivery]");
			objectSelects.add("attribute[Maximum Working Pressure]");
			objectSelects.add("attribute[Duty Cycle]");

			DomainObject doSpecSheet = DomainObject.newInstance(context, sSpecSheetOid);
			MapList mlSubSheets = doSpecSheet.getRelatedObjects(context, "SpecSheet", "*", objectSelects, null, false, true, (short)1, "", "",0);

			return mlSubSheets;
		}
		catch (Exception e)
		{
			throw new Exception("Error getting SubSheet Data:"+e.getMessage());
		}
	}

	/* Get all documents connected CRD structure
	 * @param context
	 * @param sCRDOid holds CRD oid
	 *
	 * @return Map holds Documents data, Documents Not Released and Documents not latest
	 *
	 */
	public Map getDocumentStructure(Context context, String sCRDOid) throws Exception
	{
		try {
			DomainObject doCRD = DomainObject.newInstance(context, sCRDOid);
			StringList objectSelects = new StringList();
			objectSelects.add("id");
			objectSelects.add("type");
			objectSelects.add("name");
			objectSelects.add("revision");
			objectSelects.add("current");
			objectSelects.add("latest");
			objectSelects.add("description");
			objectSelects.add("attribute[Current Version]");
			objectSelects.add("attribute[ELGI_BPVCompetitor]");
			objectSelects.add("format.file.name");
			objectSelects.add("format.file.capturedfile");
			objectSelects.add("format.file.format");
			DomainConstants.MULTI_VALUE_LIST.add("format.file.capturedfile");
			StringList relSelects = new StringList();
			relSelects.add("attribute[Sequence]");
			//MapList mlCDocStructure = doCRD.getRelatedObjects(context, "Document Structure", "*", objectSelects, relSelects, false, true, (short)2, "revision==last", "");
			MapList mlCDocStructure = doCRD.getRelatedObjects(context, "Document Structure", "*", objectSelects, relSelects, false, true, (short)2, "", "");
			DomainConstants.MULTI_VALUE_LIST.remove("format.file.capturedfile");
			String sNotReleasedDocNames = "";
			String sNotLatestDocNames = "";
			Iterator itr = mlCDocStructure.iterator();
			String sDocumentName = "";
			String isLatest = "";
			String sCurrentState = "";
			Map objMap = null;
			while(itr.hasNext())
			{
				objMap = (Map)itr.next();
				isLatest = (String)objMap.get("latest");
				//Added by Sathish - Starts on 7-May-2019
				sCurrentState=(String)objMap.get("current");
				//Added by Sathish - Ends on 7-May-2019
				if("FALSE".equalsIgnoreCase(isLatest))
				{
					sDocumentName = (String)objMap.get("type") + " " + (String)objMap.get("name") + " " + (String)objMap.get("revision");
					sNotLatestDocNames = "".equals(sNotLatestDocNames)? sDocumentName : (sNotLatestDocNames + ", " + sDocumentName);
				}
				//commented by Karthikeyan on 11/15/2019 - Start
				//Added by Sathish - Starts on 7-May-2019
				//if("Release".equalsIgnoreCase(isLatest))
				/*if(!"Release".equalsIgnoreCase(sCurrentState))
				{
					//Added by Sathish - Ends on 7-May-2019
					sDocumentName = (String)objMap.get("type") + " " + (String)objMap.get("name") + " " + (String)objMap.get("revision");
					sNotReleasedDocNames = "".equals(sNotReleasedDocNames)? sDocumentName : (sNotReleasedDocNames + ", " + sDocumentName);
				}*/
				//commented by Karthikeyan on 11/15/2019 - End
			}
			Map mReturn = new HashMap();
			mReturn.put("Document Structure", mlCDocStructure);
			//commented by Karthikeyan on 11/15/2019 - Start
			//mReturn.put("Documents Not Released In Structure", sNotReleasedDocNames);
			//commented by Karthikeyan on 11/15/2019 - End
			mReturn.put("Documents Not Latest In Structure", sNotLatestDocNames);
			return mReturn;
		}
		catch (Exception e)
		{
			throw new Exception("Error getting document strucuture data:"+e.getMessage());
		}
	}

	public void checkForCAGIDataSheet(Map mSpecSheetData) throws Exception
	{
		try {
			String voltage = (String)mSpecSheetData.get("attribute[Voltage]");
			String freq = (String)mSpecSheetData.get("attribute[Freq]");
			String ofsacpdttype=(String)mSpecSheetData.get("attribute[OFSACProductType]");
			// check cagi documents required
			if(("208-230/460V".equals(voltage) || "230V/460V".equals(voltage) || "208V".equals(voltage) || "230V".equals(voltage) || "460V".equals(voltage) || "575V".equals(voltage)) && "60HZ".equals(freq)&&!"AB series".equals(ofsacpdttype))
			{
				boolean bCAGIDataSheet = false;
				convertValuesToStringList(mSpecSheetData, "format.file.format");
				convertValuesToStringList(mSpecSheetData, "format.file.name");
				convertValuesToStringList(mSpecSheetData, "format.file.capturedfile");
				StringList formatlist = (StringList)mSpecSheetData.get("format.file.format");
				StringList filepathlist = (StringList)mSpecSheetData.get("format.file.name");
				StringList capturedfilepathlist = (StringList)mSpecSheetData.get("format.file.capturedfile");
				StringList slFilteredFiles = null;
				StringList slFilteredFileCapturedFilePaths = null;
				for (int i=0,j=formatlist.size(); i<j; i++)
				{
					String sFormat = (String) formatlist.get(i);
					String sFileName = (String) filepathlist.get(i);
					if (("generic".equals(sFormat) && sFileName.contains("CU")))
					{
						bCAGIDataSheet = true;
						break;
					}
				}
				if (!bCAGIDataSheet)
				{
					throw new Exception("Missing CAGI Data Sheet for SpecSheet "+(StringList)mSpecSheetData.get("name"));
				}
			}
		}
		catch (Exception e)
		{
			throw new Exception("Error while cagi file mandatory check:"+e.getMessage());
		}
	}

	public void checkForManadatoryDocsInStructure(MapList mlCDocStructure, Map mTPLData) throws Exception
	{
		try {
			StringList slMandatoryDocuments = new StringList();
			String prodgroup = (String) mTPLData.get("attribute[Product Group Type]");
			String strModelVariant = (String) mTPLData.get("attribute[Elgi_ModelVariant]");
			String strProductSegment = (String) mTPLData.get("attribute[Elgi_ProductSegment]");
			boolean bFlag = false;
			if(strProductSegment != null && !strProductSegment.isEmpty() && strProductSegment.equalsIgnoreCase("ACCESSORIES"))
			{
				bFlag = true;
			}
			if(prodgroup.contains("EPSAC") || prodgroup.contains("DPSAC") || prodgroup.contains("RDC"))
			{
				if(bFlag)
				{
					slMandatoryDocuments.addAll(slMandatoryDocsForAccessories);
				}
				else
				{
					slMandatoryDocuments.addAll(slMandatoryDocsForEPSACDPSACRCD);
				}
			
				
			}
			//Added by Karthikeyan for AB Series on Nov-06-2019 - Start
			else if (prodgroup.contains("OFSAC") && strProductSegment.equalsIgnoreCase("AB SERIES")) {
				slMandatoryDocuments.addAll(slMandatoryDocsForOFSAC);
				slMandatoryDocuments.remove("Electrical drawing-Control module");
				slMandatoryDocuments.remove("Electrical drawing-Power module");
			}
			//Added by Karthikeyan for AB Series on Nov-06-2019 - End
			
			else if (prodgroup.contains("OFSAC"))
			{
				slMandatoryDocuments.addAll(slMandatoryDocsForOFSAC);
				if(strModelVariant.equalsIgnoreCase("OF 45A") || strModelVariant.equalsIgnoreCase("OF 55A") || strModelVariant.equalsIgnoreCase("OF 75A") || strModelVariant.equalsIgnoreCase("OF 22A") || strModelVariant.equalsIgnoreCase("OF 45A") || strModelVariant.equalsIgnoreCase("OF 30A") || strModelVariant.equalsIgnoreCase("OF 37A") || strModelVariant.equalsIgnoreCase("OF 355") || strModelVariant.equalsIgnoreCase("OF 400") || strModelVariant.equalsIgnoreCase("OF 450") || strModelVariant.equalsIgnoreCase("OF45AV") || strModelVariant.equalsIgnoreCase("OF75AV") || strModelVariant.equalsIgnoreCase("OF55AV"))
				{
					slMandatoryDocuments.remove("Electrical drawing-Control module");
					slMandatoryDocuments.remove("Electrical drawing-Power module");
				}
				
			}
			else
			{
				return;
			}
			StringList slDocStructureTypes = new StringList();
			Iterator itr = mlCDocStructure.iterator();
			while(itr.hasNext())
			{
				Map mDocData = (Map)itr.next();
				String sType = (String) mDocData.get("type");
				slDocStructureTypes.add(sType);
			}
			for (int i=0,j=slMandatoryDocuments.size(); i<j; i++)
			{
				String sMandatoryType = (String) slMandatoryDocuments.get(i);
				if (!slDocStructureTypes.contains(sMandatoryType))
				{
					throw new Exception("Document "+sMandatoryType+" Missing from Document Structure");
				}
			}
		}
		catch (Exception e)
		{
			throw new Exception("Error while mandatory docs check:"+e.getMessage());
		}
	}

	// Metods to post attribute data into database
	public void partData(Connection connection, Map mInputData) throws Exception
	{
		try
		{
		writeToFile(DETAILED_REPORT_PATH, "****Inside partData****", true);
		Map mTPLData = (Map) mInputData.get("TPL Data");
		Map mSpecSheetData = (Map) mInputData.get("SpecSheet Data");
		MapList mlSubSheets = (MapList) mInputData.get("SubSheet Data");

		String tplno = (String) mTPLData.get("attribute[Search Key II]");
		String tplrev = (String) mTPLData.get("revision");
		String tpldescription = (String) mTPLData.get("description");
		String prodgroup = (String) mTPLData.get("attribute[Product Group Type]");
		String pg = "";
		if(prodgroup.contains("Accessorie"))
		{
			pg = "ACCESSORIES";
		}
		else
		{
		int indx = prodgroup.indexOf("-");
		String pg1 = prodgroup.substring(0,indx);
		int indx1 = prodgroup.indexOf("(");
		int indx2 = prodgroup.length();
		pg = prodgroup.substring(indx1+1,indx2-1);
		}
		String country = (String) mTPLData.get("attribute[Elgi_Country]");
		String voltage = (String) mTPLData.get("attribute[Elgi_VoltageVariant]");
		String phasevariant = (String) mTPLData.get("attribute[Elgi_PhaseVariant]");
		String prodsegment = (String) mTPLData.get("attribute[Elgi_ProductSegment]");
		String prodseries = (String) mTPLData.get("attribute[Elgi_ProductSeries]");
		String coolingtype = (String) mTPLData.get("attribute[Elgi_CoolingType]");
		String featurevariant = (String) mTPLData.get("attribute[Elgi_FeatureVariant]");
		String modelvariant = (String) mTPLData.get("attribute[Elgi_ModelVariant]");
		String powervariant = (String) mTPLData.get("attribute[Elgi_PowerVariant]");
		String pressurevariant = (String) mTPLData.get("attribute[Elgi_PressureVariant]");
		String lubtype = (String) mTPLData.get("attribute[Elgi_LubType]");
		String mountingtype = (String) mTPLData.get("attribute[Elgi_MountingType]");
		String drivetype = (String) mTPLData.get("attribute[Elgi_DriveType]");
		String mktseg = (String) mTPLData.get("attribute[Elgi_MarketSegment]");
		String locoseg = (String) mTPLData.get("attribute[Elgi_LocoSegment]");
		if(("EQ".equals(prodseries)||"EV".equals(prodseries) || "EG".equals(prodseries) || "EG-P".equals(prodseries) || "EN".equals(prodseries) || "EPSAC - SKID".equals(prodseries) || "EPSAC - TROLLEY".equals(prodseries) || prodgroup.contains("OFSAC") || prodsegment.equals("ACCESSORIES") || prodsegment.equals("Centrifugal")||prodsegment.equals("Vacuum")))
		{
			if(prodgroup.contains("OFSAC")){
				phasevariant = "NA";
			}
			String pressureunit = "";
			String powerunit = "";
			String cfmunit = "cfm";
			String cfm = "{";
			String pow = "{";
			String wp = "{";
			String specunit = (String) mSpecSheetData.get("attribute[SpecUnit]");
			if(!"".equals(specunit))
			{
				if(specunit.equals("SI"))
					pressureunit = "bar.g";
				else if(specunit.equals("Imperial")||specunit.equals("SIcumIMPERIAL"))
					pressureunit = "psi.g";
				if(specunit.equals("SI")||specunit.equals("SIcumIMPERIAL"))
					powerunit = "kW";
				else if(specunit.equals("Imperial"))
					powerunit = "hp";
			}

			Map mSubSheetObj = null;
			for (int i=0; i<mlSubSheets.size(); i++)
			{
				mSubSheetObj = (Map) mlSubSheets.get(i);
				String subsheetname = (String) mSubSheetObj.get("name");
				boolean flag = subsheetname.startsWith(tplno);
				if(flag)
				{
					String cfmvalue="";
					cfmvalue = (String) mSubSheetObj.get("attribute[Free Air Delivery Imperial]");
					if("EN SERIES".equals(prodseries) || "INDUSTRIAL".equals(prodseries) || "RR-RAILWAYS".equals(prodseries))
						cfmvalue = roundvalueonezero(cfmvalue);
					else
						cfmvalue=roundvaluetwozero(cfmvalue);

					cfm += cfmvalue + ",";
					if("SI".equals(specunit))
					{
						String powvalue = (String) mSubSheetObj.get("attribute[Main Motor Rating SI]");
						String wpvalue = (String) mSubSheetObj.get("attribute[Working Pressure SI]");
						powvalue = roundvaluetwozero(powvalue);
						pow += powvalue + ",";
						wp += wpvalue + ",";
					}
					else if("Imperial".equals(specunit))
					{
						String powvalue = (String) mSubSheetObj.get("attribute[Main Motor Rating Imperial]");
						String wpvalue = (String) mSubSheetObj.get("attribute[Working Pressure Imperial]");
						powvalue = roundvaluetwozero(powvalue);
						pow += powvalue + ",";
						wp += wpvalue + ",";
					}
					else if("SIcumIMPERIAL".equals(specunit))
					{
						String powvalue = (String) mSubSheetObj.get("attribute[Main Motor Rating SI]");
						String wpvalue = (String) mSubSheetObj.get("attribute[Working Pressure Imperial]");
						powvalue = roundvaluetwozero(powvalue);
						pow += powvalue + ",";
						if("EG".equals(prodseries) || "EN".equals(prodseries))
							wp += wpvalue + ",";
					}
				}
			}
			if(!prodsegment.equals("ACCESSORIES"))
			{
				if(cfm.equals("{"))
				throw new Exception ("Incorrect cfm value");
				if(pow.equals("{"))
				throw new Exception ("Incorrect power value");
				if(wp.equals("{"))
				throw new Exception ("Incorrect working pressure value");

				int cfmlength = cfm.length();
				int powlength = pow.length();
				int wplength = wp.length();
				cfm = cfm.substring(0,cfmlength-1);
				pow = pow.substring(0,powlength-1);
				wp = wp.substring(0,wplength-1);
				cfm += "}";
				pow += "}";
				wp += "}";
			
			}
			else
			{
				int cfmlength = cfm.length();
				int powlength = pow.length();
				int wplength = wp.length();
				if(cfm.contains(","))
				{
					cfm = cfm.substring(0,cfmlength-1);
				}
				if(pow.contains(","))
				{
					pow = pow.substring(0,powlength-1);
				}
				if(wp.contains(","))
				{
					wp = wp.substring(0,wplength-1);
				}
				
				
				cfm += "}";
				pow += "}";
				wp += "}";
			}
			writeToFile(DETAILED_REPORT_PATH, "select * from "+ATTRIBUTE_TABLE+" where tpl like '%"+tplno+"%' and tpl_rev like '%"+tplrev+"%'", true);
			boolean bDataExists = executeQuery(connection, "select * from "+ATTRIBUTE_TABLE+" where tpl like '%"+tplno+"%' and tpl_rev like '%"+tplrev+"%'");
			if(bDataExists)
			{
				writeToFile(DETAILED_REPORT_PATH, "Update Attribute Data: tplno:"+tplno+" tplrev:"+tplrev, true);
				writeToFile(DETAILED_REPORT_PATH, "UPDATE "+ATTRIBUTE_TABLE+" SET tpl_desc='"+tpldescription+"',prod_group='"+pg+"',country='"+country+"',voltage='"+voltage+"',phase='"+phasevariant+"',prod_segment='"+prodsegment+"',prod_series='"+prodseries+"',cooling_type='"+coolingtype+"',feature_variant='"+featurevariant+"',model_variant='"+modelvariant+"',power_variant='"+powervariant+"',pressure_variant='"+pressurevariant+"',lube_type='"+lubtype+"',mount_type='"+mountingtype+"',drive_type='"+drivetype+"',cfm='"+cfm+"',cfm_uom='"+cfmunit+"',power='"+pow+"',power_uom='"+powerunit+"',mkt_seg='"+mktseg+"',loco_seg='"+locoseg+"',pressures='"+wp+"',pr_uom='"+pressureunit+"' WHERE tpl like '%"+tplno+"%' and tpl_rev like '%"+tplrev+"%'", true);
				executeUpdate(connection, "UPDATE "+ATTRIBUTE_TABLE+" SET tpl_desc='"+tpldescription+"',prod_group='"+pg+"',country='"+country+"',voltage='"+voltage+"',phase='"+phasevariant+"',prod_segment='"+prodsegment+"',prod_series='"+prodseries+"',cooling_type='"+coolingtype+"',feature_variant='"+featurevariant+"',model_variant='"+modelvariant+"',power_variant='"+powervariant+"',pressure_variant='"+pressurevariant+"',lube_type='"+lubtype+"',mount_type='"+mountingtype+"',drive_type='"+drivetype+"',cfm='"+cfm+"',cfm_uom='"+cfmunit+"',power='"+pow+"',power_uom='"+powerunit+"',mkt_seg='"+mktseg+"',loco_seg='"+locoseg+"',pressures='"+wp+"',pr_uom='"+pressureunit+"' WHERE tpl like '%"+tplno+"%' and tpl_rev like '%"+tplrev+"%'");
			}
			else {
				writeToFile(DETAILED_REPORT_PATH, "Insert Attribute Data: tplno:"+tplno+" tplrev:"+tplrev, true);
				writeToFile(DETAILED_REPORT_PATH,"INSERT INTO "+ATTRIBUTE_TABLE+"(tpl,tpl_desc,prod_group,country,voltage,phase,prod_segment,prod_series,cooling_type,feature_variant,model_variant,power_variant,pressure_variant,lube_type,mount_type,drive_type,cfm,cfm_uom,power,power_uom,mkt_seg,loco_seg,tpl_rev,pressures,pr_uom) VALUES ('"+tplno+"','"+tpldescription+"','"+pg+"','"+country+"','"+voltage+"','"+phasevariant+"','"+prodsegment+"','"+prodseries+"','"+coolingtype+"','"+featurevariant+"','"+modelvariant+"','"+powervariant+"','"+pressurevariant+"','"+lubtype+"','"+mountingtype+"','"+drivetype+"','"+cfm+"','"+cfmunit+"','"+pow+"','"+powerunit+"','"+mktseg+"','"+locoseg+"','"+tplrev+"','"+wp+"','"+pressureunit+"')", true);
				executeUpdate(connection, "INSERT INTO "+ATTRIBUTE_TABLE+"(tpl,tpl_desc,prod_group,country,voltage,phase,prod_segment,prod_series,cooling_type,feature_variant,model_variant,power_variant,pressure_variant,lube_type,mount_type,drive_type,cfm,cfm_uom,power,power_uom,mkt_seg,loco_seg,tpl_rev,pressures,pr_uom) VALUES ('"+tplno+"','"+tpldescription+"','"+pg+"','"+country+"','"+voltage+"','"+phasevariant+"','"+prodsegment+"','"+prodseries+"','"+coolingtype+"','"+featurevariant+"','"+modelvariant+"','"+powervariant+"','"+pressurevariant+"','"+lubtype+"','"+mountingtype+"','"+drivetype+"','"+cfm+"','"+cfmunit+"','"+pow+"','"+powerunit+"','"+mktseg+"','"+locoseg+"','"+tplrev+"','"+wp+"','"+pressureunit+"')");
			}
		}
		}
		catch (Exception e)
		{
			writeToFile(DETAILED_REPORT_PATH, "Error==="+e.toString(), true);
			e.printStackTrace();
		}

	}

	public void partDataDPSAC(Connection connection, Map mInputData) throws Exception
	{
		try
		{
		writeToFile(DETAILED_REPORT_PATH, "****Inside partDataDPSAC****", true);
		Map mTPLData = (Map) mInputData.get("TPL Data");
		Map mSpecSheetData = (Map) mInputData.get("SpecSheet Data");
		MapList mlSubSheets = (MapList) mInputData.get("SubSheet Data");
		String prodgroup = (String)mTPLData.get("attribute[Product Group Type]");
		if(prodgroup.contains("DPSAC"))
		{
			int indx = prodgroup.indexOf("-");
			String pg1 = prodgroup.substring(0,indx);
			int indx1 = prodgroup.indexOf("(");
			int indx2 = prodgroup.length();
			String pg = prodgroup.substring(indx1+1,indx2-1);
			String tplno = (String)mTPLData.get("attribute[Search Key II]");
			String tplrev = (String)mTPLData.get("revision");
			String tpldescription = (String)mTPLData.get("description");
			String country = (String)mTPLData.get("attribute[Elgi_Country]");
			String prodsegment = (String)mTPLData.get("attribute[Elgi_ProductSegment]");
			String prodseries = (String)mTPLData.get("attribute[Elgi_ProductSeries]");
			String modelvariant = (String)mTPLData.get("attribute[Elgi_ModelVariant]");

			String cfmvalue="";
			String cfmunit = "cfm";
			String wpvalue="";
			String wpvalue_uom = "bar.g";
			String dutycycle="";
			String enginemake="";
			String enginepower="";
			String enginepoweruom = "HP";
			String mountingtype = (String)mSpecSheetData.get("attribute[SkidorTrolley]");
			String enginemodel = (String)mSpecSheetData.get("attribute[EngineModel]");

			Map mSubSheetObj = null;
			for (int i=0; i<mlSubSheets.size(); i++)
			{
				mSubSheetObj = (Map) mlSubSheets.get(i);
				String subsheetname = (String) mSubSheetObj.get("name");
				enginemake = (String) mSubSheetObj.get("attribute[Engine Make]");
				enginepower = (String) mSubSheetObj.get("attribute[Nett Engine power output]");
				boolean flag=subsheetname.startsWith(tplno);
				if(flag)
				{
					cfmvalue = (String) mSubSheetObj.get("attribute[Maximum Free Air Delivery]");
					wpvalue = (String) mSubSheetObj.get("attribute[Maximum Working Pressure]");
					dutycycle = (String) mSubSheetObj.get("attribute[Duty Cycle]");
				}
			}

			String sysdate="";
			writeToFile(DETAILED_REPORT_PATH, "select * from "+DPSAC_ATTRIBUTE_TABLE+" where tpl like '%"+tplno+"%' and tpl_rev like '%"+tplrev+"%'", true);
			boolean bDataExists = executeQuery(connection, "select * from "+DPSAC_ATTRIBUTE_TABLE+" where tpl like '%"+tplno+"%' and tpl_rev like '%"+tplrev+"%'");
			if(bDataExists)
			{
				writeToFile(DETAILED_REPORT_PATH, "Update Attribute Data: tplno:"+tplno+" tplrev:"+tplrev, true);
				writeToFile(DETAILED_REPORT_PATH, "UPDATE "+DPSAC_ATTRIBUTE_TABLE+" SET tpl_desc='"+tpldescription+"',prod_group'"+pg+"',country'"+country+"',prod_segment'"+prodsegment+"',prod_series'"+prodseries+"',model_variant'"+modelvariant+"',max_wp'"+wpvalue+"',max_wp_uom'"+wpvalue_uom+"',duty_cycle'"+dutycycle+"',mount_type'"+mountingtype+"',engine_make'"+enginemake+"',engine_model'"+enginemodel+"',engine_power'"+enginepower+"',engine_power_uom'"+enginepoweruom+"',fad'"+cfmvalue+"',fad_uom'"+cfmunit+"',efdate'"+sysdate+"',exp_date'"+sysdate+"' WHERE tpl like '%"+tplno+"%' and tpl_rev like '%"+tplrev+"%'", true);
				executeUpdate(connection, "UPDATE "+DPSAC_ATTRIBUTE_TABLE+" SET tpl_desc='"+tpldescription+"',prod_group='"+pg+"',country='"+country+"',prod_segment='"+prodsegment+"',prod_series='"+prodseries+"',model_variant='"+modelvariant+"',max_wp='"+wpvalue+"',max_wp_uom='"+wpvalue_uom+"',duty_cycle='"+dutycycle+"',mount_type='"+mountingtype+"',engine_make='"+enginemake+"',engine_model='"+enginemodel+"',engine_power='"+enginepower+"',engine_power_uom='"+enginepoweruom+"',fad='"+cfmvalue+"',fad_uom='"+cfmunit+"',efdate=NULL,exp_date=NULL WHERE tpl like '%"+tplno+"%' and tpl_rev like '%"+tplrev+"%'");
			}
			else {
				writeToFile(DETAILED_REPORT_PATH, "Insert Attribute Data: tplno:"+tplno+" tplrev:"+tplrev, true);
				writeToFile(DETAILED_REPORT_PATH,  "INSERT INTO "+DPSAC_ATTRIBUTE_TABLE+"(tpl,tpl_desc,prod_group,country,prod_segment,prod_series,model_variant,max_wp,max_wp_uom,duty_cycle,mount_type,engine_make,engine_model,engine_power,engine_power_uom,fad,fad_uom,tpl_rev,efdate,exp_date) VALUES ('"+tplno+"','"+tpldescription+"','"+pg+"','"+country+"','"+prodsegment+"','"+prodseries+"','"+modelvariant+"','"+wpvalue+"','"+wpvalue_uom+"','"+dutycycle+"','"+mountingtype+"','"+enginemake+"','"+enginemodel+"','"+enginepower+"','"+enginepoweruom+"','"+cfmvalue+"','"+cfmunit+"','"+tplrev+"',"+sysdate+","+sysdate+")", true);
				executeUpdate(connection, "INSERT INTO "+DPSAC_ATTRIBUTE_TABLE+"(tpl,tpl_desc,prod_group,country,prod_segment,prod_series,model_variant,max_wp,max_wp_uom,duty_cycle,mount_type,engine_make,engine_model,engine_power,engine_power_uom,fad,fad_uom,tpl_rev,efdate,exp_date) VALUES ('"+tplno+"','"+tpldescription+"','"+pg+"','"+country+"','"+prodsegment+"','"+prodseries+"','"+modelvariant+"','"+wpvalue+"','"+wpvalue_uom+"','"+dutycycle+"','"+mountingtype+"','"+enginemake+"','"+enginemodel+"','"+enginepower+"','"+enginepoweruom+"','"+cfmvalue+"','"+cfmunit+"','"+tplrev+"',NULL,NULL)");
			}
		}
		}
		catch (Exception e)
		{
			writeToFile(DETAILED_REPORT_PATH, "Update Attribute DPSCA: " +e.getMessage() , true);
			throw new Exception("Error Update Attribute DPSAC :"+e.getMessage());
		}

	}

	public void partDataReceip(Connection connection, Map mInputData) throws Exception
	{
		writeToFile(DETAILED_REPORT_PATH, "****Inside partDataReceip****", true);
		Map mTPLData = (Map) mInputData.get("TPL Data");
		Map mSpecSheetData = (Map) mInputData.get("SpecSheet Data");
		MapList mlSubSheets = (MapList) mInputData.get("SubSheet Data");

		String tplno = (String)mTPLData.get("attribute[Search Key II]");
		String tplrev = (String)mTPLData.get("revision");
		String tpldescription = (String)mTPLData.get("description");
		String prodgroup = (String)mTPLData.get("attribute[Product Group Type]");
		int indx = prodgroup.indexOf("-");
		String pg1 = prodgroup.substring(0,indx);
		int indx1 = prodgroup.indexOf("(");
		int indx2 = prodgroup.length();
		String pg = prodgroup.substring(indx1+1,indx2-1);
		if(pg.equals("DP")||pg.equals("NGC"))
			pg="RAC";
		String coolingtype = (String)mTPLData.get("attribute[Elgi_CoolingType]");
		String country = (String)mTPLData.get("attribute[Elgi_Country]");
		String drivetype = (String)mTPLData.get("attribute[Elgi_DriveType]");
		String featurevariant = (String)mTPLData.get("attribute[Elgi_FeatureVariant]");
		String lubtype = (String)mTPLData.get("attribute[Elgi_LubType]");
		String modelvariant = (String)mTPLData.get("attribute[Elgi_ModelVariant]");
		String mountingtype = (String)mTPLData.get("attribute[Elgi_MountingType]");
		String phasevariant = (String)mTPLData.get("attribute[Elgi_PhaseVariant]");
		String powervariant = (String)mTPLData.get("attribute[Elgi_PowerVariant]");
		String pressurevariant = (String)mTPLData.get("attribute[Elgi_PressureVariant]");
		String prodsegment = (String)mTPLData.get("attribute[Elgi_ProductSegment]");
		String prodseries = (String)mTPLData.get("attribute[Elgi_ProductSeries]");
		String voltage = (String)mTPLData.get("attribute[Elgi_VoltageVariant]");
		String mktseg = (String)mTPLData.get("attribute[Elgi_MarketSegment]");
		String locoseg = (String)mTPLData.get("attribute[Elgi_LocoSegment]");
		String pressureunit="bar.g";
		String powerunit = "hp";
		String cfmunit = "";
		String prod_type = "NA";
		String cat = "NA";
		System.out.println("@@@@@@@@prodsegment@@@@@@@@@@"+prodsegment);
		if("INDUSTRIAL".equals(prodseries)||("NA".equals(prodseries)) || prodsegment.equals("RAILWAY"))
		{
			String specunit = (String)mSpecSheetData.get("attribute[SpecUnit]");
			String cfm="{";
			String pow = "{";
			String wp = "{";
			cfmunit = "cfm";
			//phasevariant = "NA";
			Map mSubSheetObj = null;
			for (int i=0; i<mlSubSheets.size(); i++)
			{
				mSubSheetObj = (Map) mlSubSheets.get(i);
				String subsheetname = (String) mSubSheetObj.get("name");
				boolean flag = subsheetname.startsWith(tplno);
				if(flag)
				{
					String cfmvalue = (String) mSubSheetObj.get("attribute[Maximum Free Air Delivery]");
					cfmvalue = roundvaluetwozero(cfmvalue);
					cfm += cfmvalue + ",";
					String powvalue = (String) mSubSheetObj.get("attribute[Main Motor Rating Imperial]");
					powvalue = roundvaluetwozero(powvalue);
					String wpvalue = (String) mSubSheetObj.get("attribute[Maximum Working Pressure]");
					pow += powvalue + ",";
					wp += wpvalue + ",";
				}
			}

			if(cfm.equals("{"))
				throw new Exception ("Incorrect cfm value");
			if(pow.equals("{"))
				throw new Exception ("Incorrect power value");
			if(wp.equals("{"))
				throw new Exception ("Incorrect working pressure value");

			int cfmlength = cfm.length();
			int powlength = pow.length();
			int wplength = wp.length();
			cfm = cfm.substring(0,cfmlength-1);
			pow = pow.substring(0,powlength-1);
			wp = wp.substring(0,wplength-1);
			cfm += "}";
			pow += "}";
			wp += "}";
			writeToFile(DETAILED_REPORT_PATH, "select * from "+ATTRIBUTE_TABLE+" where tpl like '%"+tplno+"%' and tpl_rev like '%"+tplrev+"%'", true);
			boolean bDataExists = executeQuery(connection, "select * from "+ATTRIBUTE_TABLE+" where tpl like '%"+tplno+"%' and tpl_rev like '%"+tplrev+"%'");
			System.out.println("@@@@@@@@prodsegment@@@@@bDataExistsbDataExists@@@@@"+bDataExists);
			if(bDataExists)
			{
				writeToFile(DETAILED_REPORT_PATH, "Update Attribute Data: tplno:"+tplno+" tplrev:"+tplrev, true);
				executeUpdate(connection, "UPDATE "+ATTRIBUTE_TABLE+" SET tpl_desc='"+tpldescription+"',prod_group='"+pg+"',country='"+country+"',voltage='"+voltage+"',phase='"+phasevariant+"',prod_segment='"+prodsegment+"',prod_series='"+prodseries+"',cooling_type='"+coolingtype+"',feature_variant='"+featurevariant+"',model_variant='"+modelvariant+"',power_variant='"+powervariant+"',pressure_variant='"+pressurevariant+"',lube_type='"+lubtype+"',mount_type='"+mountingtype+"',drive_type='"+drivetype+"',cfm='"+cfm+"',cfm_uom='"+cfmunit+"',power='"+pow+"',power_uom='"+powerunit+"',mkt_seg='"+mktseg+"',loco_seg='"+locoseg+"',pressures='"+wp+"',pr_uom='"+pressureunit+"' WHERE tpl like '%"+tplno+"%' and tpl_rev like '%"+tplrev+"%'");
			}
			else {
				writeToFile(DETAILED_REPORT_PATH, "Insert Attribute Data: tplno:"+tplno+" tplrev:"+tplrev, true);
				writeToFile(DETAILED_REPORT_PATH, "INSERT INTO "+ATTRIBUTE_TABLE+"(tpl,tpl_desc,prod_group,country,voltage,phase,prod_segment,prod_series,cooling_type,feature_variant,model_variant,power_variant,pressure_variant,lube_type,mount_type,drive_type,cfm,cfm_uom,power,power_uom,mkt_seg,loco_seg,tpl_rev,pressures,pr_uom) VALUES ('"+tplno+"','"+tpldescription+"','"+pg+"','"+country+"','"+voltage+"','"+phasevariant+"','"+prodsegment+"','"+prodseries+"','"+coolingtype+"','"+featurevariant+"','"+modelvariant+"','"+powervariant+"','"+pressurevariant+"','"+lubtype+"','"+mountingtype+"','"+drivetype+"','"+cfm+"','"+cfmunit+"','"+pow+"','"+powerunit+"','"+mktseg+"','"+locoseg+"','"+tplrev+"','"+wp+"','"+pressureunit+"')", true);
				executeUpdate(connection, "INSERT INTO "+ATTRIBUTE_TABLE+"(tpl,tpl_desc,prod_group,country,voltage,phase,prod_segment,prod_series,cooling_type,feature_variant,model_variant,power_variant,pressure_variant,lube_type,mount_type,drive_type,cfm,cfm_uom,power,power_uom,mkt_seg,loco_seg,tpl_rev,pressures,pr_uom) VALUES ('"+tplno+"','"+tpldescription+"','"+pg+"','"+country+"','"+voltage+"','"+phasevariant+"','"+prodsegment+"','"+prodseries+"','"+coolingtype+"','"+featurevariant+"','"+modelvariant+"','"+powervariant+"','"+pressurevariant+"','"+lubtype+"','"+mountingtype+"','"+drivetype+"','"+cfm+"','"+cfmunit+"','"+pow+"','"+powerunit+"','"+mktseg+"','"+locoseg+"','"+tplrev+"','"+wp+"','"+pressureunit+"')");
			}
		}
	}

	/* Post SpecSheet Revisions to CRD DataBase
	 * @param context
	 * @param Map holds CRD eco data
	 * @param Connection holds connection to crd db
	 *
	 * @return Map holds Specsheet posting status
	 *
	 */
	public Map doPostSpecSheetToCRD(Context context, Map mECOData, Connection connection)throws Exception
    {
		int iResult = 0;
		String sErrorMessage = "";
		Map mStatus = new HashMap();
		mStatus.put("action", iResult);
		String strCRDPostingFlag = (String)mECOData.get("attribute[ELGI_SpecSheetPostingFlag]");
		// Already Posted - Skip
		if("Posted".equals(strCRDPostingFlag))
		{
			return mStatus;
		}
		// Get Affected CRD objects (Requested Change is For Release)
		StringList objectSelects = new StringList();
		objectSelects.add("id");
		objectSelects.add("type");
		objectSelects.add("name");
		objectSelects.add("revision");
		objectSelects.add("description");
		objectSelects.add("attribute[SpecUnit]");
		objectSelects.add("attribute[EngineModel]");
		objectSelects.add("attribute[SkidorTrolley]");
		objectSelects.add("attribute[Voltage]");
		objectSelects.add("attribute[Freq]");
		objectSelects.add("format.file.format");
		objectSelects.add("format.file.name");
		objectSelects.add("format.file.capturedfile");
		objectSelects.add("previous.name");
		objectSelects.add("previous.revision");
		DomainConstants.MULTI_VALUE_LIST.add("format.file.format");
		DomainConstants.MULTI_VALUE_LIST.add("format.file.capturedfile");
		String strECOID = (String) mECOData.get("id");
		DomainObject doECO = DomainObject.newInstance(context, strECOID);
		// get Affected SpecSheets data modell change as per 2020x
		//MapList mlSpecSheet = doECO.getRelatedObjects(context, "Affected Item,New Part / Part SpecSheet", "SpecSheet", objectSelects, null, false, true, (short)1, "", "attribute[Requested Change]=='For Release'",0);
		//Modification as per 2020x data model
		MapList mlRealizedChanges =getCORelatedRealizedChanges(context,strECOID);
				
		MapList mlSpecSheet = typeFilterRealizedChanges(context,mlRealizedChanges,"SpecSheet");
		DomainConstants.MULTI_VALUE_LIST.remove("format.file.format");
		DomainConstants.MULTI_VALUE_LIST.remove("format.file.capturedfile");
		System.out.println("SpecSheetSize =="+mlSpecSheet.size());
		if(mlSpecSheet.size()>0)
		{
			sErrorMessage = "<table border=1 align=left><tr><th>SpecSheet Name</th><th>SpecSheet Revision</th><th>Error Message</th></tr>";
			// Iterate and update each CRD data
			Iterator itr = mlSpecSheet.iterator();
			while(itr.hasNext())
			{
				Map mSpecSheetData = (Map)itr.next();
				String sSpecSheetOid = (String) mSpecSheetData.get("id");
				// get tpls related to specsheet
				writeToFile(DETAILED_REPORT_PATH, "Processing SpecSheet:"+(String) mSpecSheetData.get("name"), true);
				MapList mlTPLsAndRelatedCRDData = getSpecSheetTPLs(context, sSpecSheetOid, (String) mSpecSheetData.get("name"));
				Map mInputData = new HashMap();
				mInputData.put("SpecSheet Data", mSpecSheetData);
				mInputData.put("Change Data", mECOData);
				mInputData.put("TPLsAndRelatedCRD Data", mlTPLsAndRelatedCRDData);
				try {
					// validations
					writeToFile(DETAILED_REPORT_PATH, "Validate SpecSheet Data", true);
					validateSpecSheetData(context, mInputData);
					// Update SpecSheet data
					writeToFile(DETAILED_REPORT_PATH, "Update SpecSheet Data", true);
					updateSpecSheetDocData(context, mInputData, connection);
				}
				catch (Exception ex)
				{
					// catch error message
					iResult = 1;
					sErrorMessage = sErrorMessage + "<tr><td>"+(String) mSpecSheetData.get("name")+"</td><td>"+(String) mSpecSheetData.get("revision")+"</td><td>"+ex.getMessage()+"</td></tr>";
				}
			}
			if(iResult==0) // Success - commit db
			{
				connection.commit();
				try
				{
					ContextUtil.pushContext(context);
					doECO.setAttributeValue(context, "ELGI_SpecSheetPostingFlag", "Posted");
					mStatus.put("Posting Flag", "Posted");
				}
				finally
				{
					ContextUtil.popContext(context);
				}
				sErrorMessage = sErrorMessage + "<tr><td colspan=\"3\">Post CRD Successfull</td></tr>";
			}
			else // Fail - rollback db
			{
				connection.rollback();
			}
			sErrorMessage = sErrorMessage + "</table>";
		}
		mStatus.put("action", iResult);
		mStatus.put("message", sErrorMessage);
		return mStatus;
	}

	/* get tpls related to specsheet
	 * @param context
	 * @param string holds sSpecSheet Oid
	 *
	 * @return Map MapList holds list of related tpl's data
	 *
	 */
	public MapList getSpecSheetTPLs(Context context, String sSpecSheetOid, String sSpecSheetName) throws Exception
	{
		try
		{
			MapList mlSpecSheetTPLs = new MapList();
			DomainObject doSpecSheet = DomainObject.newInstance(context, sSpecSheetOid);
			StringList objectSelects = new StringList();
			objectSelects.add("id");
			objectSelects.add("name");
			objectSelects.add("revision");
			objectSelects.add("current");
			objectSelects.add("description");
			objectSelects.add("attribute[Search Key II]");
			objectSelects.add("attribute[Product Group Type]");
			objectSelects.add("attribute[Elgi_ProductSegment]");
			objectSelects.add("attribute[Elgi_ProductSeries]");
			objectSelects.add("attribute[Elgi_CoolingType]");
			objectSelects.add("attribute[Elgi_Country]");
			objectSelects.add("attribute[Elgi_DriveType]");
			objectSelects.add("attribute[Elgi_FeatureVariant]");
			objectSelects.add("attribute[Elgi_LubType]");
			objectSelects.add("attribute[Elgi_ModelVariant]");
			objectSelects.add("attribute[Elgi_MountingType]");
			objectSelects.add("attribute[Elgi_PhaseVariant]");
			objectSelects.add("attribute[Elgi_PowerVariant]");
			objectSelects.add("attribute[Elgi_PressureVariant]");
			objectSelects.add("attribute[Elgi_VoltageVariant]");
			objectSelects.add("attribute[Elgi_MarketSegment]");
			objectSelects.add("attribute[Elgi_LocoSegment]");
			objectSelects.addElement("previous.id");
			// Get Latest SpecSheet TPLs
			MapList mlTPLs = doSpecSheet.getRelatedObjects(context, "SpecSheetTPL", "*", objectSelects, null, false, true, (short)1, "revision==last", "",0);//upgraded to 2020x
			Map objMap = null;
			for (int x=0,y=mlTPLs.size(); x<y; x++)
			{
				objMap = (Map) mlTPLs.get(x);
				String sCurrentState = (String) objMap.get("current");
				String sTPLOid = (String) objMap.get("id");
				// Get TPL Related CRD Data
				Map mCRDData = getTPLRelatedCRDData(context, sTPLOid);
				// Skip if TPL has no CRD
				if (mCRDData == null)
				{
					writeToFile(DETAILED_REPORT_PATH, "Skip, TPL "+(String) objMap.get("name")+" has no CRD", true);
					continue;
				}
				if (!"Release".equals(sCurrentState)) { // If Latest TPL not Released, get Prev Rev TPL data
					sTPLOid = (String) objMap.get("previous.id");
					if (sTPLOid != null && !"".equals(sTPLOid))
					{
						DomainObject doTPL = DomainObject.newInstance(context, sTPLOid);
						// Check SpecSheet is part of Prev Rev TPL
						MapList mlSpecSheets = doTPL.getRelatedObjects(context, "SpecSheetTPL", "*", objectSelects, null, true, false, (short)1, "name==\""+sSpecSheetName+"\"", "",0);//upgraded to 2020x
						if (mlSpecSheets.size()==0)
						{ // Skip If SpecSheet newly added to TPL
							writeToFile(DETAILED_REPORT_PATH, "Skip, SpecSheet newly added to TPL "+(String) objMap.get("name"), true);
							continue;
						}
						objMap = doTPL.getInfo(context, objectSelects);
					}
					else { // Skip if Latest TPL not Released and No previous Revision
						writeToFile(DETAILED_REPORT_PATH, "Skip if Latest TPL not Released and No previous Revision", true);
						continue;
					}
				}
				objMap.put("CRD Data", mCRDData);
				mlSpecSheetTPLs.add(objMap);
			}
			return mlSpecSheetTPLs;
		}
		catch (Exception e)
		{
			throw new Exception("Error getting TPL data:"+e.getMessage());
		}
	}

	public Map getTPLRelatedCRDData(Context context, String sTPLOid) throws Exception
	{
		try
		{
			Map mCRDData = null;
			DomainObject doTPL = DomainObject.newInstance(context, sTPLOid);
			StringList objectSelects = new StringList();
			objectSelects.add("id");
			objectSelects.add("name");
			objectSelects.add("revision");
			objectSelects.add("current");
			objectSelects.addElement("previous.id");
			// get latest CRDs connected to TPL
			MapList mlCRDs = doTPL.getRelatedObjects(context, "ELGI_CR Document", "*", objectSelects, null, false, true, (short) 1, "revision==last", "", 0);
			// Skip No CRD connected or More than one CRD connected
			if (mlCRDs.size() == 1)
			{
				mCRDData = (Map) mlCRDs.get(0);
				String sCurrentState = (String)mCRDData.get("current");
				if(!"Release".equals(sCurrentState))
				{ // Latest CRD not Released
					String sCRDOid = (String)mCRDData.get("previous.id");
					if (sCRDOid != null && !"".equals(sCRDOid))
					{ // Get Previous Rev CRD data
						DomainObject doCRD = DomainObject.newInstance(context, sCRDOid);
						mCRDData = doCRD.getInfo(context, objectSelects);
					}
					else
					{ // Skip if Latest CRD not Released and CRD has no Previous Revision
						mCRDData = null;
						writeToFile(DETAILED_REPORT_PATH, "Skip if Latest CRD not Released and CRD has no Previous Revision", true);
					}
				}
			}
			return mCRDData;
		}
		catch (Exception e)
		{
			throw new Exception("Error getting CRD data:"+e.getMessage());
		}
	}

	public void validateSpecSheetData(Context context, Map mInputData) throws Exception
	{
		Map mSpecSheetData = (Map) mInputData.get("SpecSheet Data");
		String sSpecSheetOid = (String) mSpecSheetData.get("id");
		String sName = (String) mSpecSheetData.get("name");
		MapList mlSubSheets = getSubSheetData(context, sSpecSheetOid);
		// Check for SubSheet
		if(mlSubSheets.size() == 0)
		{
			throw new Exception ("SubSheet is missing for the SpecSheet "+sName);
		}
		mInputData.put("SubSheet Data", mlSubSheets);
	}

	/* update specsheet data
	 * @param context
	 * @param Map holds data required to post specsheet
	 * @param connection holds connection to db
	 *
	 */
	public void updateSpecSheetDocData(Context context, Map mInputData, Connection connection) throws Exception
	{
		Map mSpecSheetData = (Map) mInputData.get("SpecSheet Data");
		writeToFile(DETAILED_REPORT_PATH, "mSpecSheetData:---------1111-----:"+mSpecSheetData, true);
		String sSpecSheetOid = (String) mSpecSheetData.get("id");
		String type = (String)mSpecSheetData.get("type");
		String revision = (String)mSpecSheetData.get("revision");
		String description = (String)mSpecSheetData.get("description");
		String sequence = (String)mSpecSheetData.get("attribute[Sequence]");
		MapList mlTPLsAndRelatedCRDData = (MapList) mInputData.get("TPLsAndRelatedCRD Data");
		Iterator itr = mlTPLsAndRelatedCRDData.iterator();
		while(itr.hasNext())
		{
			Map mTPLData = (Map)itr.next();
			String tplno = (String) mTPLData.get("attribute[Search Key II]");
			String tplrev = (String) mTPLData.get("revision");
			mInputData.put("TPL Data", mTPLData);
			Map mCRDData = (Map)mTPLData.get("CRD Data");
			mCRDData.put("attribute[Sequence]","1");
			String crdref = (String) mCRDData.get("name");
			String crdrev = (String) mCRDData.get("revision");
			mInputData.put("CRD Data", mCRDData);
			/*
			// Check for data exists in cdoc database
			boolean bDataExists = executeQuery(connection, "select * from "+CDOC_TABLE+" where tpl like '%"+tplno+"%' and tpl_rev like '%"+tplrev+"%' and crd_ref like '%"+crdref+"%' and crd_rev like '%"+crdrev+"%' and doc_type like '%"+type+"%' and doc_rev like '%"+revision+"%'");
			// if data already exists - skip posting
			if(bDataExists)
			{
				continue;
			}
			*/
			// Update attribute db
			updateCRDAttr(connection, mInputData);
			// post specsheet document data to cdoc db
			writeToFile(DETAILED_REPORT_PATH, "mSpecSheetData::"+mSpecSheetData, true);
			updateSpecSheet(connection, mInputData);
			//updateCDoc(connection, mInputData, mSpecSheetData);
			// Expire Previous
			
			mInputData.put("Document Data", mSpecSheetData);
			expirePreviousRevDocument(mInputData, connection);
		}
	}

	public Map doPostCDocsToCRD(Context context, Map mECOData, Connection connection)throws Exception
    {
		
		int iResult = 0;
		String sErrorMessage = "";
		Map mStatus = new HashMap();
		mStatus.put("action", iResult);
		String strCRDPostingFlag = (String)mECOData.get("attribute[ELGI_CRDDocPostingFlag]");
		// Already Posted - Skip
		//System.out.println("strCRDPostingFlag=="+strCRDPostingFlag);
		if("Posted".equals(strCRDPostingFlag))
		{
			return mStatus;
		}
		// Get Affected CRD objects (Requested Change is For Release)
		StringList objectSelects = new StringList();
		objectSelects.add("id");
		objectSelects.addElement("type");
		objectSelects.addElement("name");
		objectSelects.addElement("revision");
		objectSelects.addElement("revisions");
		objectSelects.addElement("description");
		objectSelects.addElement("attribute[ELGI_BPVCompetitor]");
		objectSelects.addElement("previous.id");
		objectSelects.addElement("previous.attribute[ELGI_BPVCompetitor]");
		objectSelects.addElement("previous.revision");
		objectSelects.add("format.file.name");
		objectSelects.add("format.file.capturedfile");
		objectSelects.add("attribute[Current Version]");
		DomainConstants.MULTI_VALUE_LIST.add("format.file.capturedfile");
		String strECOID = (String) mECOData.get("id");
		DomainObject doECO = DomainObject.newInstance(context, strECOID);
		//Gets the Affected Items
		//MapList mlCDocs = doECO.getRelatedObjects(context, "Affected Item,New Part / Part SpecSheet", "*", objectSelects, null, false, true, (short)1, "policy=='CRD Related Document'", "attribute[Requested Change]=='For Release'",0);
		MapList mlRealizedChanges =getCORelatedRealizedChanges(context,strECOID);
		MapList mlCDocs = PolicyFilterRealizedChanges(context,mlRealizedChanges,"CRD Related Document");
		System.out.println("CRD DOCUMENTS SIZE=="+mlCDocs.size());
		DomainConstants.MULTI_VALUE_LIST.remove("format.file.capturedfile");
		MapList mlCDocuments = new MapList();
		//Ajai - Product Manual Document Revision getting Structure
		try
		{
		if(mlCDocs.size()>0)
		{
			for(int i=0;i<mlCDocs.size();i++)
			{
				Map mCDocData = (Map)mlCDocs.get(i);
				writeToFile(DETAILED_REPORT_PATH, "mCDocData:"+mCDocData, true);
				mlCDocuments.add(mCDocData);
				if("Product Manual Document".equals((String)mCDocData.get("type")))
				{
					String sPMid = (String)mCDocData.get("id");
					DomainObject doProductManual = new DomainObject(sPMid);
					String sPrevPMId = doProductManual.getInfo(context,"previous.id");
					if(sPMid != null && !sPMid.isEmpty() && sPrevPMId != null && !sPrevPMId.isEmpty())
					{
						Map oMap = compareDocumentStructure(context,sPMid,sPrevPMId);
						MapList mlDocumentList = (MapList)oMap.get("Product Manual Compare Structure");
						System.out.println("mlDocumentList=="+mlDocumentList);
						if(mlDocumentList.size() > 0)
						{
							for(int j=0;j<mlDocumentList.size();j++)
							{
								System.out.println("Inside while");
								Map mDocumentData = (Map)mlDocumentList.get(j);
								mDocumentData.put("New_BOM","True");
								mDocumentData.put("PM_Id",sPMid);
								mlCDocs.add(mDocumentData);
								System.out.println("Inside while End");
							}
						}
					}
				}
			}
		}
		}
		catch(Exception e)
		{
			e.printStackTrace();
		}
		System.out.println("mlCDocs=="+mlCDocs);
		//Ajai - Product Manual Document Revision getting Structure
		try
		{
		if(mlCDocs.size()>0)
		{
			StringList slAffectedPMOids = new StringList();
			sErrorMessage = "<table border=1 align=left><tr><th>Product Manual Document Name</th><th>Product Manual Document Revision</th><th>Error Message</th></tr>";
			Iterator itr = mlCDocs.iterator();
			while(itr.hasNext())
			{
				Map mCDocData = (Map)itr.next();
			
				writeToFile(DETAILED_REPORT_PATH, "Processing Document:"+(String) mCDocData.get("name"), true);
				if("Product Manual Document".equals((String)mCDocData.get("type")))
				{
					slAffectedPMOids.add((String)mCDocData.get("id"));
				}
				String sCDocOid = (String) mCDocData.get("id");
				String sCDocPrevOid = (String) mCDocData.get("previous.id");
				// get CRDs and tpls related to document
				Map mInputData = new HashMap();
				String sChildDocBOM = (String) mCDocData.get("New_BOM");
					if(!"True".equalsIgnoreCase(sChildDocBOM))
					{
					Map mCRDsAndRelatedTPLData = getCRDsAndRelatedTPLData(context, sCDocOid, sCDocPrevOid);
					MapList mlCRDsAndRelatedTPLData = (MapList) mCRDsAndRelatedTPLData.get("CRDsAndRelatedTPL Data");
					System.out.println("mlCRDsAndRelatedTPLData ==>"+mlCRDsAndRelatedTPLData.size());
					System.out.println("mlCRDsAndRelatedTPLData ==>"+mlCRDsAndRelatedTPLData.toString());
					mInputData.put("Document Data", mCDocData);
					mInputData.put("Change Data", mECOData);
					mInputData.put("CRDsAndRelatedTPL Data", mlCRDsAndRelatedTPLData);
					mInputData.put("Affected PM Oids", slAffectedPMOids);
					}
					else
					{
						String sRelatedPMId = (String) mCDocData.get("PM_Id");
						String sRelatedSequecne = (String) mCDocData.get("attribute[Sequence]");
						Map mPMCRDsAndRelatedTPLData = getPMCRDsAndRelatedTPLData(context, sRelatedPMId,sRelatedSequecne);
						System.out.println("mPMCRDsAndRelatedTPLData==="+mPMCRDsAndRelatedTPLData);
						MapList mlCRDsAndRelatedTPLData = (MapList) mPMCRDsAndRelatedTPLData.get("CRDsAndRelatedTPL Data");
					System.out.println("mCDocData==="+mCDocData);
					mInputData.put("Document Data", mCDocData);
					mInputData.put("Change Data", mECOData);
					mInputData.put("CRDsAndRelatedTPL Data", mlCRDsAndRelatedTPLData);
					mInputData.put("Affected PM Oids", slAffectedPMOids);
					}
				try
				{
					// Update SpecSheet data
					writeToFile(DETAILED_REPORT_PATH, "Updating Document Data", true);
					System.out.println("mInputData==="+mInputData);
					updateCDocData(context, mInputData, connection);
					// Update Product Manual Document Version
					writeToFile(DETAILED_REPORT_PATH, "Updating Product Manual Document Version", true);
					updateProductManualDocumentVersion(context, mInputData, connection);
				}
				catch (Exception ex)
				{
					// catch error message
					iResult = 1;
					sErrorMessage = sErrorMessage + "<tr><td>"+(String) mCDocData.get("name")+"</td><td>"+(String) mCDocData.get("revision")+"</td><td>"+ex.getMessage()+"</td></tr>";
				}
				//System.out.println("iResult==="+iResult);
				if(iResult==0) // Success - commit db
				{
					connection.commit();
					try {
						ContextUtil.pushContext(context);
						// update flag
						doECO.setAttributeValue(context, "ELGI_CRDDocPostingFlag", "Posted");
						mStatus.put("Posting Flag", "Posted");
					}
					finally
					{
						ContextUtil.popContext(context);
					}
					sErrorMessage = sErrorMessage + "<tr><td colspan=\"3\">Post CRD Successfull</td></tr>";
				}
				else // Fail - rollback db
				{
					connection.rollback();
				}
				sErrorMessage = sErrorMessage + "</table>";
			}
			mStatus.put("action", iResult);
			mStatus.put("message", sErrorMessage);
		}
		}
		catch(Exception e)
		{
			e.printStackTrace();
		}
		return mStatus;
	}

	public void updateCDocData(Context context, Map mInputData, Connection connection) throws Exception
	{
		Map mDocumentData = (Map) mInputData.get("Document Data");
		String sDocumentOid = (String) mDocumentData.get("id");
		String type = (String)mDocumentData.get("type");
		String revision = (String)mDocumentData.get("revision");
		String description = (String)mDocumentData.get("description");
		String sequence = (String)mDocumentData.get("attribute[Sequence]");
		MapList mlCRDsAndRelatedTPLData = (MapList) mInputData.get("CRDsAndRelatedTPL Data");
		Iterator itr = mlCRDsAndRelatedTPLData.iterator();
		//System.out.println("mlCRDsAndRelatedTPLData=="+mlCRDsAndRelatedTPLData);
		while(itr.hasNext())
		{
			Map mCRDData = (Map)itr.next();
			String crdref = (String) mCRDData.get("name");
			String crdrev = (String) mCRDData.get("revision");
			Map mTPLData = (Map)mCRDData.get("TPL Data");
			String tplno = (String) mTPLData.get("attribute[Search Key II]");
			String tplrev = (String) mTPLData.get("revision");
			
			/*
			boolean bDataExists = executeQuery(connection, "select * from "+CDOC_TABLE+" where tpl like '%"+tplno+"%' and tpl_rev like '%"+tplrev+"%' and crd_ref like '%"+crdref+"%' and crd_rev like '%"+crdrev+"%' and doc_type like '%"+type+"%' and doc_rev like '%"+revision+"%'");
			// if data already exists - skip posting
			if(bDataExists)
			{
				writeToFile(DETAILED_REPORT_PATH, "Skip, Already Exists tplno:"+tplno+" tpl_rev:"+tplrev+" crdref:"+crdref+" crd_rev:"+crdrev+" doc_type:"+type+" doc_rev:"+revision, true);
				continue;
			}
			*/
			sequence = (String)mCRDData.get("attribute[Sequence]");
			writeToFile(DETAILED_REPORT_PATH, "sequence::"+sequence, true);
			StringList slSequence = FrameworkUtil.split(sequence, "|");
			//System.out.println("sequence====="+sequence);
			for(int i=0;i<slSequence.size();i++)
			{
			mDocumentData.put("attribute[Sequence]", (String)slSequence.get(i));
			mCRDData.put("attribute[Sequence]", (String)slSequence.get(i));
			// post document data to cdoc db
			mInputData.put("TPL Data", mTPLData);
			mInputData.put("CRD Data", mCRDData);
			System.out.println("Going ot update CDOC -->");
			System.out.println("mTPLData"+mTPLData.toString());
			System.out.println("COMPLETE INPUT DATA"+mInputData.toString());
			System.out.println("COMPLETE mDocumentData DATA"+mDocumentData.toString());
			updateCDoc(connection, mInputData, mDocumentData);
			// Expire Previous
			System.out.println("START EXPIRE===");
			expirePreviousRevDocument(mInputData, connection);
			}
		}
	}

	public void updateProductManualDocumentVersion(Context context, Map mInputData, Connection connection) throws Exception
	{
		try
		{
			MapList mlCRDsAndRelatedTPLData = (MapList) mInputData.get("CRDsAndRelatedTPL Data");
			StringList slAffectedPMOids = (StringList) mInputData.get("Affected PM Oids");
			Map mUpdatedPMOids = new HashMap();
			Iterator itr = mlCRDsAndRelatedTPLData.iterator();
			StringList slObjectSelects = new StringList();
			slObjectSelects.add("id");
			slObjectSelects.add("revision");
			slObjectSelects.add("current");
			slObjectSelects.add("attribute[Current Version]");
			String type = "Product Manual Document";
			while(itr.hasNext())
			{
				Map mCRDData = (Map)itr.next();
				String crdref = (String) mCRDData.get("name");
				String crdrev = (String) mCRDData.get("revision");
				String sCRDOid = (String) mCRDData.get("id");
				DomainObject doCRD = DomainObject.newInstance(context, sCRDOid);
				MapList mlPM = doCRD.getRelatedObjects(context, "Document Structure", type, slObjectSelects, null, false, true, (short)1, "", "",0);
				Map mPMData = null;
				if(mlPM.size() > 0)
				{
					mPMData = (Map) mlPM.get(0);
					String sCurrentState = (String) mPMData.get("current");
					if (!"Release".equals(sCurrentState))
					{
						mPMData = null;
					}
				}
				if (mPMData == null)
				{
					mlPM = doCRD.getRelatedObjects(context, "Document Structure History", type, slObjectSelects, null, false, true, (short)1, "", "",0);
					if(mlPM.size() > 0)
					{
						mPMData = (Map) mlPM.get(0);
					}
				}
				if (mPMData != null)
				{
					String sPMOid = (String) mPMData.get("id");
					//System.out.println("CRD slAffectedPMOids>>"+slAffectedPMOids);
					//System.out.println("CRD sPMOid>>"+sPMOid);
					if (slAffectedPMOids.contains(sPMOid))
					{
						continue;
					}
					String revision = (String) mPMData.get("revision") +"."+ (String) mPMData.get("attribute[Current Version]");
					//System.out.println("PM.. revision>>>"+revision);
					int iCurrentVersion = Integer.parseInt((String) mPMData.get("attribute[Current Version]"));
					//System.out.println("PM.. iCurrentVersion>>>"+iCurrentVersion);
					int iNewVersion = iCurrentVersion + 1;
					String sPMNewRevision = (String) mPMData.get("revision") +"."+ iNewVersion;
					//System.out.println("sPMNewRevision>>>"+sPMNewRevision);
					
					//System.out.println("Update Version Command>>>"+"UPDATE "+CDOC_TABLE+" SET doc_rev='"+sPMNewRevision+"' where crd_ref like '%"+crdref+"%' and crd_rev like '%"+crdrev+"%' and doc_type like '%"+type+"%' and doc_rev like '%"+revision+"%'");
					
					
					boolean bDataExists = executeQuery(connection, "select * from "+CDOC_TABLE+" where crd_ref like '%"+crdref+"%' and crd_rev like '%"+crdrev+"%' and doc_type like '%"+type+"%' and doc_rev like '%"+sPMNewRevision+"%'");
					
					if(!bDataExists){
					executeUpdate(connection, "UPDATE "+CDOC_TABLE+" SET doc_rev='"+sPMNewRevision+"' where crd_ref like '%"+crdref+"%' and crd_rev like '%"+crdrev+"%' and doc_type like '%"+type+"%' and doc_rev like '%"+revision+"%'");
					mUpdatedPMOids.put(sPMOid, ""+iNewVersion);
					}
				}
			}
			//System.out.println("mUpdatedPMOids>>");
			java.util.Set keySet = mUpdatedPMOids.keySet();
			itr = keySet.iterator();
			while(itr.hasNext())
			{
				String sPMOid = (String)itr.next();
				String sCurrentVersion = (String) mUpdatedPMOids.get(sPMOid);
				DomainObject doPM = DomainObject.newInstance(context, sPMOid);
				doPM.setAttributeValue(context, "Current Version", sCurrentVersion);
			}
		}
		catch (Exception e)
		{
			throw new Exception("Error Updateing PM version:"+e.getMessage());
		}
	}

	public Map getCRDsAndRelatedTPLData(Context context, String sCDocOid, String sCDocPrevOid) throws Exception
	{
		try
		{
			Map returnMap = new HashMap();
			String isProducManualSubDocument = "FALSE";
			MapList mlCRDsAndRelatedTPLData = new MapList();
			StringList objectSelects = new StringList();
			objectSelects.add("id");
			objectSelects.add("type");
			objectSelects.add("name");
			objectSelects.add("revision");
			objectSelects.add("current");
			objectSelects.add("attribute[Search Key II]");
			objectSelects.add("previous.id");
			StringList relSelects = new StringList();
			relSelects.add("attribute[Sequence]");
			// Get Previous Document Parents in Document Strucuture
			MapList mlPrevCRDs = new MapList();
			if (sCDocPrevOid!=null && !"".equals(sCDocPrevOid))
			{
				DomainObject doPrevCDoc = DomainObject.newInstance(context, sCDocPrevOid);
				mlPrevCRDs = doPrevCDoc.getRelatedObjects(context, "Document Structure,Document Structure History", "*", objectSelects, relSelects, true, false, (short)2, "", "",0);//upgraded to 2020x
			}
			// Get Current Document latest Parents in Document Strucuture
			DomainObject doCDoc = DomainObject.newInstance(context, sCDocOid);
			MapList mlCRDs = doCDoc.getRelatedObjects(context, "Document Structure", "*", objectSelects, relSelects, true, false, (short)2, "revision==last", "",0);
			for (int x=0, y=mlCRDs.size(); x<y; x++)
			{
				Map mCRDData = (Map)mlCRDs.get(x);
				String sDocuentType = (String) mCRDData.get("type");
				if("CRD".equals(sDocuentType))
				{ // Get all the CRDs the document related to
					String sCRDOid = (String) mCRDData.get("id");
					String sCurrentState = (String) mCRDData.get("current");
					if(!"Release".equals(sCurrentState))
					{ //Get previous data CRD data if Latest CRD is not yet released
						String sPrevCRDOid = (String) mCRDData.get("previous.id");
						writeToFile(DETAILED_REPORT_PATH, "sPrevCRDOid:::"+sPrevCRDOid, true);
						if (sPrevCRDOid!=null && !"".equals(sPrevCRDOid))
						{
							boolean isInPrevStructure = false;
							String sSequence = "";
							//  Check document is part of previous revision or new Added
							for (int i=0, j=mlPrevCRDs.size(); i<j; i++)
							{
								Map objMap = (Map)mlPrevCRDs.get(i);
								// If document part of previous CRD, capture sequence of previous strucutre
								//if(!sPrevCRDOid.contains((String) objMap.get("id"))) {
								if(sPrevCRDOid.equals((String) objMap.get("id")))
								{
									isInPrevStructure = true;
									//sSequence = (String) objMap.get("attribute[Sequence]");
									break;
								}
							}
							if(!isInPrevStructure)
							{ // Skip, If document not part of previous strucutre
								writeToFile(DETAILED_REPORT_PATH, "Skip, If document not part of previous strucutre CRD:"+(String) mCRDData.get("name"), true);
								continue;
							}
							else
							{
								DomainObject doCRD = DomainObject.newInstance(context, sPrevCRDOid);
								mCRDData = doCRD.getInfo(context, objectSelects);
								//mCRDData.put("attribute[Sequence]", sSequence);
							}
						}
						else
						{ // Skip if Latest CRD not yet Released and no revision
							writeToFile(DETAILED_REPORT_PATH, "Skip if Latest CRD not yet Released and no revision CRD:"+(String) mCRDData.get("name"), true);
							continue;
						}
					}
					// Update Sequence
					DomainObject doCRD = DomainObject.newInstance(context, sCRDOid);
					MapList mlCDocs = doCRD.getRelatedObjects(context, "Document Structure", "*", objectSelects, relSelects, false, true, (short)2, "", "");
					
					for (int i=0, j=mlCDocs.size(); i<j; i++) {
						Map mCdocData = (Map)mlCDocs.get(i);
						String sType = (String)mCdocData.get("type");
						if (sCDocOid.equals((String)mCdocData.get("id"))) {
							String sSequence = (String)mCRDData.get("attribute[Sequence]");
							if (sSequence != null && !"".equals(sSequence) && (sType.equalsIgnoreCase("GA Document") || sType.equalsIgnoreCase("Electrical Drawing Document") || sType.equalsIgnoreCase("P and I Drawing") || sType.equalsIgnoreCase("Electrical drawing-Control module") || sType.equalsIgnoreCase("Electrical drawing-Power module"))){
								sSequence = sSequence + "|" + (String)mCdocData.get("attribute[Sequence]");
								mCRDData.put("attribute[Sequence]", sSequence);
							}
							else
							{
								mCRDData.put("attribute[Sequence]", (String)mCdocData.get("attribute[Sequence]"));
							}
							
							//break;
						}
					}
					writeToFile(DETAILED_REPORT_PATH, "mCRDData:::"+mCRDData, true);
					MapList mlTPLs = doCRD.getRelatedObjects(context, "ELGI_CR Document", "*", objectSelects, null, true, false, (short) 1, "revision==last", "", 0);
					if(mlTPLs.size() == 0){ // Skip, if no TPLs Connected
						writeToFile(DETAILED_REPORT_PATH, "Skip, if no TPLs Connected CRD:"+(String) mCRDData.get("name"), true);
						continue;
					}
					Map mTPLData = (Map)mlTPLs.get(0);
					sCurrentState = (String) mTPLData.get("current");
					if(!"Release".equals(sCurrentState)){ // Get previous TPL if TPL not Yet Released
						String sPrevTPLOid = (String) mTPLData.get("previous.id");
						if (sPrevTPLOid!=null && !"".equals(sPrevTPLOid))
						{
							DomainObject doTPL = DomainObject.newInstance(context, sPrevTPLOid);
							mTPLData = doTPL.getInfo(context, objectSelects);
						}
						else { // Skip, if Latest TPL not Released and No Revisions
							writeToFile(DETAILED_REPORT_PATH, "Skip, if Latest TPL not Released and No Revisions CRD:"+(String) mCRDData.get("name"), true);
							continue;
						}
					}
					mCRDData.put("TPL Data", mTPLData);
					mlCRDsAndRelatedTPLData.add(mCRDData);
				}
				else if ("Product Manual Document".equals(sDocuentType)){
					isProducManualSubDocument = "TRUE";
				}
			}
			returnMap.put("Product Manual Sub Document", isProducManualSubDocument);
			returnMap.put("CRDsAndRelatedTPL Data", mlCRDsAndRelatedTPLData);
			return returnMap ;
		}
		catch (Exception e)
		{
			throw new Exception("Error getting CRD Data:"+e.getMessage());
		}
	}

	/* get crd data
	 * @param context
	 * @param string holds crd oid
	 *
	 * @return Map holds crd data
	 */
	public Map getCRDData(Context context, String sCRDOid) throws Exception
	{
		DomainObject doCRD = DomainObject.newInstance(context, sCRDOid);
		StringList objectSelects = new StringList();
		objectSelects.add("id");
		objectSelects.add("name");
		objectSelects.add("revision");
		objectSelects.add("current");
		objectSelects.add("latest");
		objectSelects.addElement("previous.name");
		objectSelects.addElement("previous.revision");
		Map mCRDData = doCRD.getInfo(context, objectSelects);

		return mCRDData;
	}

	/* expire previous revision document data
	 * @param context
	 * @param string holds crd oid
	 *
	 */
	public void expirePreviousRevDocument(Map mInputData, Connection connection) throws Exception
	{
		try {
		//System.out.println("START EXPIRE METHOD===");
			Map mDocumentData = (Map) mInputData.get("Document Data");
			String prevrev = (String) mDocumentData.get("previous.revision");
			// Set expiry data If previous revision exists
			String type = (String) mDocumentData.get("type");
			if(prevrev != null && !"".equals(prevrev))
			{
				
				String name =  (String) mDocumentData.get("name");
				String revision =  (String) mDocumentData.get("revision");
				if("BPV Document".equals(type))
				{
					String sCompetitor = (String) mDocumentData.get("previous.attribute[ELGI_BPVCompetitor]");
					if (sCompetitor != null && !"".equals(sCompetitor))
					{
						type = type + "-" + sCompetitor;
					}
				}
				Map mCRDData = (Map) mInputData.get("CRD Data");
				String crdref = (String) mCRDData.get("name");
				String crdrev = (String) mCRDData.get("revision");
				String sequence = (String) mCRDData.get("attribute[Sequence]");
				Map mChangeData = (Map) mInputData.get("Change Data");
				String sDayBeforeEffectivityDate = (String)mChangeData.get("DayBeforeEffectiveDate");
				String query = "";
				if(sequence.equals("1"))
				{
				   query = "update "+CDOC_TABLE+" set exp_date ='"+sDayBeforeEffectivityDate+"' where crd_ref like '%"+crdref+"%' and crd_rev like '%"+crdrev+"%' and doc_rev like '%"+prevrev+"%' and doc_type='"+type+"' and doc_seq='"+sequence+"' and (exp_date IS NULL or exp_date='"+sDayBeforeEffectivityDate+"')";
				}
				else
				{
					name = name+".pdf";
					String sVal = crdref+"|"+crdrev+"|"+type+"|"+name+"|"+sequence+"|"+revision;
					String squery1 = "select crd_ref,crd_rev,doc_type,doc_name,doc_seq,doc_rev from "+CDOC_TABLE+" WHERE crd_ref like '%"+crdref+"%' and crd_rev like '%"+crdrev+"%' and doc_seq='"+sequence+"' and exp_date IS NULL";
					System.out.println("squery1---->"+squery1);
					StringList slRowList = executeGetQuery(connection, squery1);
					//System.out.println("slRowList---->"+slRowList);
					for(int k=0;k<slRowList.size();k++)
					{
						String sValue = (String)slRowList.get(k);
						//System.out.println("sValue---"+sValue);
						//System.out.println("sVal---"+sVal);
						if(!sValue.equals(sVal))
						{
							StringList slRow = FrameworkUtil.split(sValue, "|");
							query = "update "+CDOC_TABLE+" set exp_date ='"+sDayBeforeEffectivityDate+"' where crd_ref like '%"+slRow.get(0)+"%' and crd_rev like '%"+slRow.get(1)+"%' and doc_type like '%"+slRow.get(2)+"%' and doc_name like '%"+slRow.get(3)+"%' and doc_rev like '%"+slRow.get(5)+"%' and doc_seq='"+slRow.get(4)+"'";
							
						}
						
					}
				}
				writeToFile(DETAILED_REPORT_PATH, "Expire, crd_ref:"+crdref+" doc_type:"+type+" crd_rev:"+crdrev+"  doc_seq:"+sequence+" doc_rev:"+prevrev+" Expiry Date:"+sDayBeforeEffectivityDate, true);
				System.out.println("query---->"+query);
				int iRowsAffected = executeUpdate(connection, query);
				if (iRowsAffected == 0) {
					// Not required to stop if prev rev data missing in db
					//throw new Exception("Missing Previous Revision Data in CDoc DB");
					//System.out.println("HI====");
				}
			}
			else if(!type.equalsIgnoreCase("Product Manual Document"))
			{
			//System.out.println("Else if====>"+type);
				String name =  (String) mDocumentData.get("name");
				String revision =  (String) mDocumentData.get("revision");
				if(!"SpecSheet".equalsIgnoreCase(type))
				{
				if(!type.equalsIgnoreCase("CAGI Data Sheet"))
				{
				//System.out.println("Else if==11==>");
					if("BPV Document".equals(type))
					{
						String sCompetitor = (String) mDocumentData.get("previous.attribute[ELGI_BPVCompetitor]");
						if (sCompetitor != null && !"".equals(sCompetitor))
						{
							type = type + "-" + sCompetitor;
						}
					}
					Map mCRDData = (Map) mInputData.get("CRD Data");
					String crdref = (String) mCRDData.get("name");
					String crdrev = (String) mCRDData.get("revision");
					String sequence = (String) mCRDData.get("attribute[Sequence]");
					Map mChangeData = (Map) mInputData.get("Change Data");
					String sDayBeforeEffectivityDate = (String)mChangeData.get("DayBeforeEffectiveDate");
					String query = "";
					if(sequence.equals("1"))
					{
						query = "update "+CDOC_TABLE+" set exp_date ='"+sDayBeforeEffectivityDate+"' where crd_ref like '%"+crdref+"%' and crd_rev like '%"+crdrev+"%' and doc_rev like '%"+prevrev+"%' and doc_type='"+type+"' and doc_seq='"+sequence+"' and (exp_date IS NULL or exp_date='"+sDayBeforeEffectivityDate+"')";
					}
					else
					{
						name = name+".pdf";
						String sVal = crdref+"|"+crdrev+"|"+type+"|"+name+"|"+sequence+"|"+revision;
						String squery1 = "select crd_ref,crd_rev,doc_type,doc_name,doc_seq,doc_rev from "+CDOC_TABLE+" WHERE crd_ref like '%"+crdref+"%' and crd_rev like '%"+crdrev+"%' and doc_seq='"+sequence+"' and exp_date IS NULL";
						//System.out.println("squery1---->"+squery1);
						StringList slRowList = executeGetQuery(connection, squery1);
						//System.out.println("slRowList---->"+slRowList);
						for(int k=0;k<slRowList.size();k++)
						{
							String sValue = (String)slRowList.get(k);
							//System.out.println("sValue---"+sValue);
							//System.out.println("sVal---"+sVal);
							if(!sValue.equals(sVal))
							{
								StringList slRow = FrameworkUtil.split(sValue, "|");
								query = "update "+CDOC_TABLE+" set exp_date ='"+sDayBeforeEffectivityDate+"' where crd_ref like '%"+slRow.get(0)+"%' and crd_rev like '%"+slRow.get(1)+"%' and doc_type like '%"+slRow.get(2)+"%' and doc_name like '%"+slRow.get(3)+"%' and doc_rev like '%"+slRow.get(5)+"%' and doc_seq='"+slRow.get(4)+"'";
								
							}
							
						}
						
					}
					System.out.println("query-->"+query);
					int iRowsAffected = executeUpdate(connection, query);
					//System.out.println("iRowsAffected-->"+iRowsAffected);
					if (iRowsAffected == 0) {
							
						// Not required to stop if prev rev data missing in db
						//throw new Exception("Missing Previous Revision Data in CDoc DB");
					}
				}		
				}
			}
		//System.out.println("END EXPIRE METHOD===");
		}
		catch (Exception e)
		{
			//System.out.println("e===="+e.toString());
			writeToFile(DETAILED_REPORT_PATH, "Error:"+e.toString(), true);
			throw new Exception("Error expiring document data:"+e.getMessage());
		}
	}

	/* actual method to update document data to cdoc db action
	 * @param context
	 * @param map holds input to post document data to cdoc db
	 * @param connection holds connection to cdoc db
	 *
	 */
	public void updateCDoc(Connection connection, Map mInputData, Map objMap) throws Exception
	{
		try
		{
			Map mChangeData = (Map) mInputData.get("Change Data");
			String remarks = (String) mChangeData.get("Remarks");
			//String sECREffectivityDate = (String)mChangeData.get("from[ECO Change Request Input].to.attribute[Effectivity Date]");//modified for 2020x data model
			String sECREffectivityDate = (String)mChangeData.get("to[Change Order].from.attribute[Effectivity Date]");
			
			Map mTPLData = (Map) mInputData.get("TPL Data");
			String tplno = (String) mTPLData.get("attribute[Search Key II]");
			String tplrev = (String) mTPLData.get("revision");
			String sCountry = (String) mTPLData.get("attribute[Elgi_Country]");
			System.out.println("sCountry::::::::::::"+sCountry);
			Map mCRDData = (Map) mInputData.get("CRD Data");
			String crdref = (String) mCRDData.get("name");
			String crdrev = (String) mCRDData.get("revision");
			String effDate = "current_date";
			if(sECREffectivityDate !=null && !"".equals(sECREffectivityDate))
			{
				effDate = "TO_DATE('"+sECREffectivityDate+"','MM/DD/YYYY HH:MI:SS AM')";
			}
			
			writeToFile(DETAILED_REPORT_PATH, "objMap = '"+objMap+"'", true);
			String expDate = "NULL";
			
			String type = (String)objMap.get("type");
			String name = (String)objMap.get("name");
			String revision = (String)objMap.get("revision");
			String description = (String)objMap.get("description");
			String sequence = (String)objMap.get("attribute[Sequence]");
			System.out.println("sequence===="+sequence);
			writeToFile(DETAILED_REPORT_PATH, "sequence:"+sequence, true);
			if(type.equals("Product Manual Document"))
			{
				String version = (String)objMap.get("attribute[Current Version]");
				revision = revision + "." + version;
			}
			if("BPV Document".equals(type))
			{
				String sCompetitor = (String) objMap.get("attribute[ELGI_BPVCompetitor]");
					writeToFile(DETAILED_REPORT_PATH, "sCompetitor = '"+sCompetitor+"'", true);
				if (sCompetitor != null && !"".equals(sCompetitor))
				{
					type = type + "-" + sCompetitor;
				}
			}
			// insert each row for each file
			convertValuesToStringList(objMap, "format.file.format");
			convertValuesToStringList(objMap, "format.file.name");
			convertValuesToStringList(objMap, "format.file.capturedfile");
			StringList filepathlist = (StringList)objMap.get("format.file.name");
			StringList fileFormatlist = (StringList)objMap.get("format.file.format");
			//Modified for Spe sheet Multilingual Starts
			StringList capturedfilepathlist = (StringList)objMap.get("format.file.capturedfile");
			System.out.println("objMap===="+objMap);
			System.out.println("filepathlist===="+filepathlist);
			System.out.println("fileFormatlist===="+fileFormatlist);
			System.out.println("capturedfilepathlist===="+capturedfilepathlist);
						writeToFile(DETAILED_REPORT_PATH, "2320 : filepathlist:"+filepathlist, true);
						writeToFile(DETAILED_REPORT_PATH, "fileFormatlist:"+fileFormatlist, true);
						writeToFile(DETAILED_REPORT_PATH, "capturedfilepathlist:"+capturedfilepathlist, true);
				String sSpecId = (String)objMap.get("id");
				String format = "";
				DomainObject domObjSpc = null;
				boolean bSpecCheck = false;
				if(sSpecId !=null && !sSpecId.isEmpty()){
				domObjSpc = DomainObject.newInstance(context,sSpecId);
				}
				
				if(sSpecId !=null && !sSpecId.isEmpty() && type.equalsIgnoreCase("SpecSheet")){
					StringList slObjectSpecSelects = new StringList();
					//slObjectSpecSelects.addElement("attribute[Elgi_Country]");
					slObjectSpecSelects.addElement("attribute[ProductSeries]");
					System.out.println("Line sSpecId:::::::::::::::"+sSpecId);
					
					Map mSpecSheetDetail = domObjSpc.getInfo(context, slObjectSpecSelects);
					//String sCountry = (String)mSpecSheetDetail.get("attribute[Elgi_Country]");
					String sProductSeries = (String)mSpecSheetDetail.get("attribute[ProductSeries]");
					System.out.println("sCountry::::::::::::"+sCountry);
					System.out.println("sProductSeries::::::::::::"+sProductSeries);
					if(((sCountry.contains("ITALY") || sCountry.contains("AUSTRALIA") || sCountry.contains("INDIA") || sCountry.contains("NSD-ITALY")) && (sProductSeries.equalsIgnoreCase("EG")|| sProductSeries.equalsIgnoreCase("EN") || sProductSeries.equalsIgnoreCase("EQ")||sProductSeries.equalsIgnoreCase("EQB"))) || ((sCountry.contains("INDIA") || sCountry.contains("NSD-INDIA") || sCountry.contains("NSD-ITALY") || sCountry.contains("ITALY")) && name.contains("OFSAC"))){
						bSpecCheck = true;
						filepathlist=domObjSpc.getInfoList(context,"format.file.name");
						capturedfilepathlist = domObjSpc.getInfoList(context,"format.file.capturedfile"); 
						fileFormatlist = domObjSpc.getInfoList(context,"format.file.format");
						System.out.println("Line 2305:::::::::::::::"+filepathlist);
					}
				}
				
			System.out.println("objMap===="+objMap);
			System.out.println("filepathlist===="+filepathlist);
			System.out.println("fileFormatlist===="+fileFormatlist);
			System.out.println("capturedfilepathlist===="+capturedfilepathlist);
			writeToFile(DETAILED_REPORT_PATH, "filepathlist==== "+filepathlist, true);
			writeToFile(DETAILED_REPORT_PATH, "fileFormatlist "+fileFormatlist, true);
			if(filepathlist != null && !filepathlist.isEmpty() && !"".equals((String)filepathlist.get(0)))
			{
				int iNoOfFiles = filepathlist.size();
				writeToFile(DETAILED_REPORT_PATH, "iNoOfFiles:"+iNoOfFiles, true);
				
				for (int i=0; i<iNoOfFiles; i++)
				{
					String sFileName = (String)filepathlist.get(i);
					System.out.println("sFileName===="+sFileName);
					//format=MqlUtil.mqlCommand(context,"print bus $1 select $2 dump $3", sSpecId, "format.file["+sFileName+"].format", "|");
					//format = domObjSpc.getInfo(context,"format.file["+sFileName+"].format");
					//System.out.println("format===="+format);
					format = (String)fileFormatlist.get(i);
					writeToFile(DETAILED_REPORT_PATH, "INSIDECUPDATECDOC: format: "+format+"sFileName"+sFileName, true);
					if((!format.contains("generic") && !sFileName.contains("CU")) || (format.contains("generic") && type.equalsIgnoreCase("CAGI Data Sheet"))){
					String filepath = (String)capturedfilepathlist.get(i);
					System.out.println("222Select Data from crd: crdref:"+crdref+" crdrev:"+crdrev+" tplno:"+tplno+" tplrev:"+tplrev+" Document Type:"+type+" name:"+name+" Rev:"+revision+" doc_path:"+filepath+" Sequence:"+sequence);
					writeToFile(DETAILED_REPORT_PATH, "Select Data from crd: crdref:"+crdref+" crdrev:"+crdrev+" tplno:"+tplno+" tplrev:"+tplrev+" Document Type:"+type+" name:"+name+" Rev:"+revision+" doc_path:"+filepath+" Sequence:"+sequence, true);
					//boolean bDataExists = executeQuery(connection, "select * from "+CDOC_TABLE+" where tpl like '%"+tplno+"%' and tpl_rev like '%"+tplrev+"%' and crd_ref like '%"+crdref+"%' and crd_rev like '%"+crdrev+"%' and doc_type like '%"+type+"%' and doc_rev like '%"+revision+"%' and doc_seq = '"+sequence+"'");
					boolean bDataExists = executeQuery(connection, "select * from "+CDOC_TABLE+" where tpl like '%"+tplno+"%' and tpl_rev like '%"+tplrev+"%' and crd_ref like '%"+crdref+"%' and crd_rev like '%"+crdrev+"%' and doc_type like '%"+type+"%' and doc_rev like '%"+revision+"%' and doc_path like '%"+filepath+"%' and doc_seq = '"+sequence+"'");
					if(type.equalsIgnoreCase("Product Manual Document")){
						bDataExists = executeQuery(connection, "select * from "+CDOC_TABLE+" where tpl like '%"+tplno+"%' and tpl_rev like '%"+tplrev+"%' and crd_ref like '%"+crdref+"%' and crd_rev like '%"+crdrev+"%' and doc_type like '%"+type+"%' and doc_rev like '%"+revision+"%' and doc_seq = '"+sequence+"'");
					}
					System.out.println("bDataExists:::"+bDataExists);
					
					writeToFile(DETAILED_REPORT_PATH, "bDataExists:"+bDataExists, true);
					System.out.println("bDataExists=="+bDataExists);
					
					if(!bDataExists && type.equalsIgnoreCase("SpecSheet") && bSpecCheck)
					{
						String slang = "";
						slang = sFileName.substring(0,2);
						slang = slang.toLowerCase();
						if(sFileName.startsWith("MKTG"))
							slang="en";
						System.out.println("slang>>>>>>>>>>>>>>"+slang);

						writeToFile(DETAILED_REPORT_PATH, "Insert Document Structure Data: crdref:"+crdref+" crdrev:"+crdrev+" tplno:"+tplno+" tplrev:"+tplrev+" Document Type:"+type+" name:"+name+" Rev:"+revision+"slang: "+slang, true);
						writeToFile(DETAILED_REPORT_PATH, "LOGS: tplno:"+tplno+" tplrev:"+tplrev+" crdref:"+crdref+" crdrev:"+crdrev+" doc_type:"+type+" doc_path:"+filepath+" doc_rev:"+revision+" eff_date:"+effDate+" remarks:"+remarks+" exp_date:"+expDate+" doc_desc:"+description+"Language: "+slang, true);
						System.out.println("INSERT INTO "+CDOC_TABLE+"(tpl,tpl_rev,crd_ref,crd_rev,doc_type,doc_seq,doc_name,doc_path,doc_rev,eff_date,remarks,exp_date,doc_desc) VALUES ('"+tplno+"','"+tplrev+"','"+crdref+"','"+crdrev+"','"+type+"',"+sequence+",'"+name+"','"+filepath+"','"+revision+"',"+effDate+",'"+remarks+"',"+expDate+",'"+description+"')");
						executeUpdate(connection, "INSERT INTO "+CDOC_TABLE+"(tpl,tpl_rev,crd_ref,crd_rev,doc_type,doc_seq,doc_name,doc_path,doc_rev,eff_date,remarks,exp_date,doc_desc,lang) VALUES ('"+tplno+"','"+tplrev+"','"+crdref+"','"+crdrev+"','"+type+"',"+sequence+",'"+name+"','"+filepath+"','"+revision+"',"+effDate+",'"+remarks+"',"+expDate+",'"+description+"','"+slang+"')");
					}
					
					else if(!bDataExists && type.equalsIgnoreCase("SpecSheet"))
					{
						String slang = "en";
						slang = sFileName.substring(0,2);
						slang = slang.toLowerCase();
						if(sFileName.startsWith("MKTG"))
							slang="en";
						System.out.println("slang>>>>>>>>>>>>>>"+slang+" sFileName >>>>>>>>>>>"+sFileName);
						writeToFile(DETAILED_REPORT_PATH, "Insert Document Structure Data: crdref:"+crdref+" crdrev:"+crdrev+" tplno:"+tplno+" tplrev:"+tplrev+" Document Type:"+type+" name:"+name+" Rev:"+revision, true);
						writeToFile(DETAILED_REPORT_PATH, "LOGS: tplno:"+tplno+" tplrev:"+tplrev+" crdref:"+crdref+" crdrev:"+crdrev+" doc_type:"+type+" doc_path:"+filepath+" doc_rev:"+revision+" eff_date:"+effDate+" remarks:"+remarks+" exp_date:"+expDate+" doc_desc:"+description, true);
						System.out.println("INSERT INTO "+CDOC_TABLE+"(tpl,tpl_rev,crd_ref,crd_rev,doc_type,doc_seq,doc_name,doc_path,doc_rev,eff_date,remarks,exp_date,doc_desc) VALUES ('"+tplno+"','"+tplrev+"','"+crdref+"','"+crdrev+"','"+type+"',"+sequence+",'"+name+"','"+filepath+"','"+revision+"',"+effDate+",'"+remarks+"',"+expDate+",'"+description+"')");
						executeUpdate(connection, "INSERT INTO "+CDOC_TABLE+"(tpl,tpl_rev,crd_ref,crd_rev,doc_type,doc_seq,doc_name,doc_path,doc_rev,eff_date,remarks,exp_date,doc_desc,lang) VALUES ('"+tplno+"','"+tplrev+"','"+crdref+"','"+crdrev+"','"+type+"',"+sequence+",'"+name+"','"+filepath+"','"+revision+"',"+effDate+",'"+remarks+"',"+expDate+",'"+description+"','"+slang+"')");
					}
					else if(!bDataExists)
					{
						String slang = "en";
						
						writeToFile(DETAILED_REPORT_PATH, "Insert Document Structure Data: crdref:"+crdref+" crdrev:"+crdrev+" tplno:"+tplno+" tplrev:"+tplrev+" Document Type:"+type+" name:"+sFileName+" Rev:"+revision, true);
						writeToFile(DETAILED_REPORT_PATH, "LOGS: tplno:"+tplno+" tplrev:"+tplrev+" crdref:"+crdref+" crdrev:"+crdrev+" doc_type:"+type+" doc_path:"+filepath+" doc_rev:"+revision+" eff_date:"+effDate+" remarks:"+remarks+" exp_date:"+expDate+" doc_desc:"+description, true);
						System.out.println("INSERT INTO "+CDOC_TABLE+"(tpl,tpl_rev,crd_ref,crd_rev,doc_type,doc_seq,doc_name,doc_path,doc_rev,eff_date,remarks,exp_date,doc_desc) VALUES ('"+tplno+"','"+tplrev+"','"+crdref+"','"+crdrev+"','"+type+"',"+sequence+",'"+sFileName+"','"+filepath+"','"+revision+"',"+effDate+",'"+remarks+"',"+expDate+",'"+description+"')");
						executeUpdate(connection, "INSERT INTO "+CDOC_TABLE+"(tpl,tpl_rev,crd_ref,crd_rev,doc_type,doc_seq,doc_name,doc_path,doc_rev,eff_date,remarks,exp_date,doc_desc,lang) VALUES ('"+tplno+"','"+tplrev+"','"+crdref+"','"+crdrev+"','"+type+"',"+sequence+",'"+sFileName+"','"+filepath+"','"+revision+"',"+effDate+",'"+remarks+"',"+expDate+",'"+description+"','"+slang+"')");
					}
					//Modified for Spe sheet Multilingual Ends
					else if(!type.equalsIgnoreCase("Produt Manual Document") || !type.equalsIgnoreCase("SpecSheet") || !type.equalsIgnoreCase("CAGI Data Sheet"))
					{
						
						writeToFile(DETAILED_REPORT_PATH, "type = '"+type+"'", true);
						String sVal = crdref+"|"+crdrev+"|"+type+"|"+name+"|"+sequence+"|"+revision;
						writeToFile(DETAILED_REPORT_PATH, "sVal = '"+sVal+"'", true);
						String squery1 = "select crd_ref,crd_rev,doc_type,doc_name,doc_seq,doc_rev from "+CDOC_TABLE+" WHERE crd_ref like '%"+crdref+"%' and crd_rev like '%"+crdrev+"%' and doc_type like '%"+type+"%' and  doc_seq='"+sequence+"' and exp_date IS NULL";
						System.out.println("squery1---->"+squery1);
						writeToFile(DETAILED_REPORT_PATH, "squery1 = '"+squery1+"'", true);
						StringList slRowList = executeGetQuery(connection, squery1);
						System.out.println("slRowList---->"+slRowList);
						writeToFile(DETAILED_REPORT_PATH, "slRowList = '"+slRowList+"'", true);
						for(int k=0;k<slRowList.size();k++)
						{
							String sValue = (String)slRowList.get(k);
							System.out.println("sValue---"+sValue);
							System.out.println("sVal---"+sVal);
							writeToFile(DETAILED_REPORT_PATH, "sValue = '"+sValue+"'", true);
							writeToFile(DETAILED_REPORT_PATH, "sVal = '"+sVal+"'", true);
							if(!sValue.equals(sVal))
							{
								String squery = "select tpl,tpl_rev,crd_ref,crd_rev,doc_type,doc_seq,doc_name,doc_path,doc_rev,eff_date,remarks,exp_date,doc_desc from "+CDOC_TABLE+" WHERE crd_ref like '%"+crdref+"%' and crd_rev like '%"+crdrev+"%' and doc_type like '%"+type+"%' and  doc_seq='"+sequence+"' and exp_date IS NULL";
								MapList mlRowList = executeGetAllQuery(connection, squery);
								writeToFile(DETAILED_REPORT_PATH, "mlRowList = '"+mlRowList+"'", true);
								Map objectMap = (Map)mlRowList.get(0);
								String effectiveDate = "TO_DATE('"+objectMap.get("eff_date")+"','MM/DD/YYYY HH:MI:SS AM')";
								//executeUpdate(connection, "INSERT INTO "+CDOC_HISTORY_TABLE+"(tpl,tpl_rev,crd_ref,crd_rev,doc_type,doc_seq,doc_name,doc_path,doc_rev,eff_date,remarks,exp_date,doc_desc) VALUES ('"+(String)objectMap.get("tpl")+"','"+(String)objectMap.get("tpl_rev")+"','"+(String)objectMap.get("crd_ref")+"','"+(String)objectMap.get("crd_rev")+"','"+(String)objectMap.get("doc_type")+"',"+(String)objectMap.get("doc_seq")+",'"+(String)objectMap.get("doc_name")+"','"+(String)objectMap.get("doc_path")+"','"+(String)objectMap.get("doc_rev")+"',"+effectiveDate+",'"+(String)objectMap.get("remarks")+"',"+objectMap.get("exp_date")+",'"+(String)objectMap.get("doc_desc")+"')");
								writeToFile(DETAILED_REPORT_PATH, "update CDOC_HISTORY_TABLE set doc_name='"+name+"',doc_path='"+filepath+"',eff_date ="+effDate+",remarks='"+remarks+"',exp_date="+expDate+",doc_desc='"+description+"'  where tpl like '%"+tplno+"%' and tpl_rev like '%"+tplrev+"%' and crd_ref like '%"+crdref+"%' and crd_rev like '%"+crdrev+"%' and doc_type like '%"+type+"%' and doc_rev like '%"+revision+"%' and doc_seq = '"+sequence+"'", true);
								//String query="update "+CDOC_TABLE+" set doc_name='"+name+"',doc_path='"+filepath+"',eff_date ="+effDate+",remarks='"+remarks+"',exp_date="+expDate+",doc_desc='"+description+"'  where tpl like '%"+tplno+"%' and tpl_rev like '%"+tplrev+"%' and crd_ref like '%"+crdref+"%' and crd_rev like '%"+crdrev+"%' and doc_type like '%"+type+"%'  and doc_rev like '%"+revision+"%' and doc_seq = '"+sequence+"'";
								//int iRowsAffected = executeUpdate(connection, query);
								
							}
							
						}
						
					}
				} // CAGI Include
				//System.out.println("END if===");
			}
			}
			else
			{
				name = "Not Available";
				String filepath = "";
				writeToFile(DETAILED_REPORT_PATH, "Select Data from crd: crdref:"+crdref+" crdrev:"+crdrev+" tplno:"+tplno+" tplrev:"+tplrev+" Document Type:"+type+" name:"+name+" Rev:"+revision+" doc_path:"+filepath+" Sequence:"+revision, true);
				System.out.println("Select Data from crd: crdref:"+crdref+" crdrev:"+crdrev+" tplno:"+tplno+" tplrev:"+tplrev+" Document Type:"+type+" name:"+name+" Rev:"+revision+" doc_path:"+filepath+" Sequence:"+sequence);
				boolean bDataExists = executeQuery(connection, "select * from "+CDOC_TABLE+" where tpl like '%"+tplno+"%' and tpl_rev like '%"+tplrev+"%' and crd_ref like '%"+crdref+"%' and crd_rev like '%"+crdrev+"%' and doc_type like '%"+type+"%' and doc_rev like '%"+revision+"%' and doc_seq = '"+sequence+"'");
				writeToFile(DETAILED_REPORT_PATH, "bDataExists:"+bDataExists, true);
				
				if(type.equalsIgnoreCase("Product Manual Document")){
						bDataExists = executeQuery(connection, "select * from "+CDOC_TABLE+" where tpl like '%"+tplno+"%' and tpl_rev like '%"+tplrev+"%' and crd_ref like '%"+crdref+"%' and crd_rev like '%"+crdrev+"%' and doc_type like '%"+type+"%' and doc_rev like '%"+revision+"%' and doc_seq = '"+sequence+"'");
					}
				if(!bDataExists)
				{
					writeToFile(DETAILED_REPORT_PATH, "Insert Document Structure Data: crdref:"+crdref+" crdrev:"+crdrev+" tplno:"+tplno+" tplrev:"+tplrev+" Document Type:"+type+" name:"+name+" Rev:"+revision, true);
					writeToFile(DETAILED_REPORT_PATH, "LOGS: tplno:"+tplno+" tplrev:"+tplrev+" crdref:"+crdref+" crdrev:"+crdrev+" doc_type:"+type+" doc_path:"+filepath+" doc_rev:"+revision+" eff_date:"+effDate+" remarks:"+remarks+" exp_date:"+expDate+" doc_desc:"+description, true);
					
					executeUpdate(connection, "INSERT INTO "+CDOC_TABLE+"(tpl,tpl_rev,crd_ref,crd_rev,doc_type,doc_seq,doc_name,doc_path,doc_rev,eff_date,remarks,exp_date,doc_desc) VALUES ('"+tplno+"','"+tplrev+"','"+crdref+"','"+crdrev+"','"+type+"',"+sequence+",'"+name+"','"+filepath+"','"+revision+"',"+effDate+",'"+remarks+"',"+expDate+",'"+description+"')");
				}
				System.out.println("END else===");
			}
			System.out.println("END TRY===");
		}
		catch (Exception e)
		{
			writeToFile(DETAILED_REPORT_PATH, " ----6------- "+e.getMessage(), true);
			System.out.println("Error ==="+e.toString());
			e.printStackTrace();
			throw new Exception("Error updating data of document type:"+(String)objMap.get("type"));
		}
	}

	// Utility Methods
	public int executeUpdate(Connection connection, String sQuery) throws Exception
	{
		int iRowsAffected = 0;
		PreparedStatement pst = null;
		try
		{
			System.out.println("sQuery---->"+sQuery);
			pst = connection.prepareStatement(sQuery);
			iRowsAffected = pst.executeUpdate();
		}
		finally
		{
			if (pst != null)
			{
				try
				{
					connection.commit();
					pst.close();
					
				}
				catch (Exception e)
				{
				}
			}
		}
		return iRowsAffected;
	}

	public boolean executeQuery(Connection connection, String sQuery) throws Exception
	{
		boolean bDataExists = false;
		ResultSet rs = null;
		System.out.println("sQuery---->"+sQuery);
		PreparedStatement pst = null;
		try
		{
			pst = connection.prepareStatement(sQuery);
			rs = pst.executeQuery();
			if(rs!=null && rs.next())
			{
				bDataExists = true;
			}
		}
		finally
		{
			if (pst != null)
			{
				try
				{
					pst.close();
				}
				catch (Exception e)
				{
				}
			}
			if (rs != null)
			{
				try
				{
					rs.close();
				}
				catch (Exception e)
				{
				}
			}
		}
		return bDataExists;
	}
	public StringList executeGetQuery(Connection connection, String sQuery) throws Exception
	{
		boolean bDataExists = false;
		ResultSet rs = null;
		PreparedStatement pst = null;
		StringList slReturnList = new StringList();
		try
		{
			System.out.println("sQuery---->"+sQuery);
			pst = connection.prepareStatement(sQuery);
			rs = pst.executeQuery();
			
			
			while (rs.next()) {
				//System.out.println("Inside result ser ------>");
				String crdRef = rs.getString("crd_ref");
				String crdRev = rs.getString("crd_rev");
				String docType = rs.getString("doc_type");
				String docName = rs.getString("doc_name");
				String docSeq = rs.getString("doc_seq");
				String docRev = rs.getString("doc_rev");
				String sVal = (crdRef+"|"+crdRev+"|"+docType+"|"+docName+"|"+docSeq+"|"+docRev);
				slReturnList.add(sVal);
			}
			
		}
		finally
		{
			if (pst != null)
			{
				try
				{
					pst.close();
				}
				catch (Exception e)
				{
				}
			}
			if (rs != null)
			{
				try
				{
					rs.close();
				}
				catch (Exception e)
				{
				}
			}
		}
		return slReturnList;
	}
	
	public MapList executeGetAllQuery(Connection connection, String sQuery) throws Exception
	{
		boolean bDataExists = false;
		ResultSet rs = null;
		PreparedStatement pst = null;
		MapList mlReturnList = new MapList();
		try
		{
			pst = connection.prepareStatement(sQuery);
			System.out.println("sQuery---->"+sQuery);
			rs = pst.executeQuery();
			//System.out.println("rs---->"+rs);
			
			while (rs.next()) {
				Map oMap = new HashMap();
				oMap.put("tpl",rs.getString("tpl"));
				oMap.put("tpl_rev",rs.getString("tpl_rev"));
				oMap.put("crdRef",rs.getString("crd_ref"));
				oMap.put("crd_rev",rs.getString("crd_rev"));
				oMap.put("doc_type",rs.getString("doc_type"));
				oMap.put("doc_seq",rs.getString("doc_seq"));
				oMap.put("doc_name",rs.getString("doc_name"));
				oMap.put("doc_path",rs.getString("doc_path"));
				oMap.put("doc_rev",rs.getString("doc_rev"));
				oMap.put("eff_date",rs.getDate("eff_date"));
				oMap.put("remarks",rs.getString("remarks"));
				oMap.put("exp_date",rs.getDate("exp_date"));
				oMap.put("doc_desc",rs.getString("doc_desc"));
				mlReturnList.add(oMap);
			}
			
		}
		finally
		{
			if (pst != null)
			{
				try
				{
					pst.close();
				}
				catch (Exception e)
				{
				}
			}
			if (rs != null)
			{
				try
				{
					rs.close();
				}
				catch (Exception e)
				{
				}
			}
		}
		return mlReturnList;
	}
	public void closePreparedStatement(PreparedStatement pst) throws Exception
	{
		if (pst != null)
		{
			try
			{
				pst.close();
			}
			catch (Exception e)
			{
			}
		}
	}

	public void sendMail(String sSubject, String sMessage) throws Exception
	{
		try
		{
			String strFromId="plmadmin@elgi.com";

			String strTo[] = new String[2];
			//strTo[0] = "hariharan@elgi.com";
			strTo[0] = "priyak@elgi.com";
			strTo[1] = "msenthilkumar@elgi.com";
			//strTo[3] = "santhosh@elgi.com";
			//strTo[3] = "vigneshraj.s@elgi.com";
			String strCC[] = new String[2];
			strCC[0] = "vigneshraj.s@elgi.com";
			strCC[1] = "sathishc@elgi.com";

			//javaMail jM = new javaMail();
			//jM.sendJMail(strFromId, strTo, strCC, null, sSubject, sMessage);
			Map resourcePlanTemplateArgsMap = new HashMap();
			resourcePlanTemplateArgsMap.put("fromAddress",strFromId);
			resourcePlanTemplateArgsMap.put("toAddress",strTo);
			resourcePlanTemplateArgsMap.put("ccAddress", strCC);
			resourcePlanTemplateArgsMap.put("bccAddress",null);
			resourcePlanTemplateArgsMap.put("subject",sSubject);
			resourcePlanTemplateArgsMap.put("content", sMessage);
			String[] arrResourcePlanTemplateArgs =JPO.packArgs(resourcePlanTemplateArgsMap);
			JPO.invoke(context,"ELGI_javaMail", null, "sendMails",arrResourcePlanTemplateArgs, null);
		}
		catch(Exception e)
		{
			// Its okay if mail failed to send
		}
	}

	// get previous day date of Effectivity Date
	public String getDayBeforeEffectivityDate(String sECREffectivityDate) throws Exception
	{
		SimpleDateFormat sdf = new SimpleDateFormat("MM/dd/yyyy");
		java.util.Date ECREffectivityDate = sdf.parse(sECREffectivityDate);
		GregorianCalendar gc = new GregorianCalendar();
		gc.setTime(ECREffectivityDate);
		int dayBefore = gc.get(Calendar.DAY_OF_YEAR);
		gc.roll(Calendar.DAY_OF_YEAR, -1);
		int dayAfter = gc.get(Calendar.DAY_OF_YEAR);
		if(dayAfter > dayBefore)
		{
			gc.roll(Calendar.YEAR, -1);
		}
		gc.get(Calendar.DATE);
		java.util.Date dayBeforeEffectivityDate = gc.getTime();
		java.text.Format formatter = new SimpleDateFormat("dd-MMM-yy");
		String sDayBeforeEffectivityDate = formatter.format(dayBeforeEffectivityDate);

		return sDayBeforeEffectivityDate;
	}

	public StringList getStringList(MapList mlObjs, String sSelect) throws Exception
	{
		StringList sl = new StringList();
		String sValue = "";
		Map objMap = null;
		for (int i=0, j=mlObjs.size(); i<j; i++){
			objMap = (Map) mlObjs.get(i);
			sValue = (String) objMap.get(sSelect);
			sl.add(sValue);
		}
		return sl;
	}

	public void convertValuesToStringList(Map objMap, String sKey) throws Exception
	{
		try
		{
			String sValue = (String) objMap.get(sKey);
			if(sValue == null || "".equals(sValue)) {
				sValue = "";
			}
			StringList slValue = new StringList(1);
			slValue.add(sValue);
			objMap.put(sKey, slValue);
		}
		catch(ClassCastException e)
		{
			// do nothing
		}
	}

	public String roundvalueonezero(String s)
	{
		if(s.equals("") || s==null)
			s="0";
		Double dObj2 = Double.valueOf(s);
		DecimalFormat df = new DecimalFormat("0.0");
		String angleFormated = df.format(dObj2);
		return(angleFormated);
	}

	public String roundvaluetwozero(String s)
	{
		if(s.equals("") || s==null)
			s="0";
		Double dObj2 = Double.valueOf(s);
		DecimalFormat df = new DecimalFormat("0.00");
		String angleFormated = df.format(dObj2);
		return(angleFormated);
	}

	public String roundvaluethreezero(String s)
	{
		if(s.equals("") || s==null)
			s="0";
		Double dObj2 = Double.valueOf(s);
		DecimalFormat df = new DecimalFormat("0.000");
		String angleFormated = df.format(dObj2);
		return(angleFormated);
	}

	public String roundvalue(String s)
	{
		if(s.equals("") || s==null)
			s="0";
		Double dObj2 = Double.valueOf(s);
		int angleFormated = (int)Math.round(dObj2);
		return(String.valueOf(angleFormated));
	}

    public void writeToFile(String sFilePath, String s, boolean bAppend) throws Exception
    {
		try
		{
			PrintWriter pw = new PrintWriter(new FileWriter(sFilePath, bAppend));
			pw.write(s+"\n");
			pw.close();
		}
		catch (Exception e)
		{
		}
    }
	/* Compare Document Structure
	 * @param context
	 * @param string holds Product Manual Document oid
	 * @@param string holds Product Manual Document previous oid
	 * @return Map holds Document structure data
	 */
	public Map compareDocumentStructure(Context context, String sPMOid,String sPrevPMId) throws Exception
	{
		Map returnMap = new HashMap();
		DomainObject doPM = DomainObject.newInstance(context, sPMOid);
		DomainObject doPreviousPM = DomainObject.newInstance(context, sPrevPMId);
		StringList objectSelects = new StringList();
		objectSelects.add("id");
		objectSelects.addElement("type");
		objectSelects.addElement("name");
		objectSelects.addElement("revision");
		objectSelects.addElement("revisions");
		objectSelects.addElement("description");
		objectSelects.addElement("attribute[ELGI_BPVCompetitor]");
		objectSelects.addElement("previous.id");
		objectSelects.addElement("previous.attribute[ELGI_BPVCompetitor]");
		objectSelects.addElement("previous.revision");
		objectSelects.add("format.file.name");
		objectSelects.add("format.file.capturedfile");
		objectSelects.add("attribute[Current Version]");
		DomainConstants.MULTI_VALUE_LIST.add("format.file.capturedfile");
		StringList relSelects = new StringList();
		relSelects.add("attribute[Sequence]");
		MapList mlRelatedDoc = doPM.getRelatedObjects(context, "Document Structure", "*", objectSelects, relSelects, false, true, (short)1,  "policy=='CRD Related Document' && current=='Release'", "");
		MapList mlPreviousRelatedDoc = doPreviousPM.getRelatedObjects(context, "Document Structure", "*", objectSelects, relSelects, false, true, (short)1,  "policy=='CRD Related Document' && current=='Release'", "");
		StringList slDocList = new StringList();
		if(mlPreviousRelatedDoc.size() > 0)
		{
			for(int j=0;j<mlPreviousRelatedDoc.size();j++)
			{
				Map objMap = (Map)mlPreviousRelatedDoc.get(j);
				slDocList.add((String)objMap.get("id"));	
			}
		}
		//System.out.println("mlRelatedDoc=="+mlRelatedDoc);
		//System.out.println("mlPreviousRelatedDoc=="+mlPreviousRelatedDoc);
		MapList mlDocList = new MapList();
		if(mlRelatedDoc.size() > 0)
		{
			for(int i=0;i<mlRelatedDoc.size();i++)
			{
				Map oMap = (Map)mlRelatedDoc.get(i);
				String sDocId = (String)oMap.get("id");
				if(!slDocList.contains(sDocId))
				{
					mlDocList.add(oMap);
				}
				
			}
		}
		System.out.println("mlDocList=="+mlDocList);
		returnMap.put("Product Manual Compare Structure",mlDocList);
		return returnMap;
	}
	public Map getPMCRDsAndRelatedTPLData(Context context, String sPMId,String strSequecnce) throws Exception
	{
		try
		{
			Map returnMap = new HashMap();
			String isProducManualSubDocument = "FALSE";
			MapList mlCRDsAndRelatedTPLData = new MapList();
			StringList objectSelects = new StringList();
			objectSelects.add("id");
			objectSelects.add("type");
			objectSelects.add("name");
			objectSelects.add("revision");
			objectSelects.add("current");
			objectSelects.add("attribute[Search Key II]");
			objectSelects.add("previous.id");
			StringList relSelects = new StringList();
			relSelects.add("attribute[Sequence]");
			
			// Get Current Document latest Parents in Document Strucuture
			DomainObject doCDoc = DomainObject.newInstance(context, sPMId);
			MapList mlCRDs = doCDoc.getRelatedObjects(context, "Document Structure", "*", objectSelects, relSelects, true, false, (short)2, "", "");
			for (int x=0, y=mlCRDs.size(); x<y; x++)
			{
				Map mCRDData = (Map)mlCRDs.get(x);
				String sDocuentType = (String) mCRDData.get("type");
				if("CRD".equals(sDocuentType))
				{ // Get all the CRDs the document related to
					String sCRDOid = (String) mCRDData.get("id");
					String sCurrentState = (String) mCRDData.get("current");
					
					// Update Sequence
					mCRDData.put("attribute[Sequence]",strSequecnce);
					writeToFile(DETAILED_REPORT_PATH, "mCRDData:::"+mCRDData, true);
					DomainObject doCRD = new DomainObject(sCRDOid);
					MapList mlTPLs = doCRD.getRelatedObjects(context, "ELGI_CR Document", "*", objectSelects, null, true, false, (short) 1, "revision==last", "", 0);
					if(mlTPLs.size() == 0){ // Skip, if no TPLs Connected
						writeToFile(DETAILED_REPORT_PATH, "Skip, if no TPLs Connected CRD:"+(String) mCRDData.get("name"), true);
						continue;
					}
					Map mTPLData = (Map)mlTPLs.get(0);
					sCurrentState = (String) mTPLData.get("current");
					if(!"Release".equals(sCurrentState)){ // Get previous TPL if TPL not Yet Released
						String sPrevTPLOid = (String) mTPLData.get("previous.id");
						if (sPrevTPLOid!=null && !"".equals(sPrevTPLOid))
						{
							DomainObject doTPL = DomainObject.newInstance(context, sPrevTPLOid);
							mTPLData = doTPL.getInfo(context, objectSelects);
						}
						else { // Skip, if Latest TPL not Released and No Revisions
							writeToFile(DETAILED_REPORT_PATH, "Skip, if Latest TPL not Released and No Revisions CRD:"+(String) mCRDData.get("name"), true);
							continue;
						}
					}
					mCRDData.put("TPL Data", mTPLData);
					mlCRDsAndRelatedTPLData.add(mCRDData);
				}
				else if ("Product Manual Document".equals(sDocuentType)){
					isProducManualSubDocument = "TRUE";
				}
			}
			returnMap.put("Product Manual Sub Document", isProducManualSubDocument);
			returnMap.put("CRDsAndRelatedTPL Data", mlCRDsAndRelatedTPLData);
			return returnMap ;
		}
		catch (Exception e)
		{
			throw new Exception("Error getting CRD Data:"+e.getMessage());
		}
	}
	public static MapList getCORelatedRealizedChanges(Context context, String strECOID)throws Exception{
		//System.out.println("getCORelatedRealizedChanges strats............."+strECOID);
			 //ChangeOrder changeOrder = null;
		// changeOrder.setId(strECOID);
		 DomainObject dobjCO = DomainObject.newInstance(context,strECOID);
		 //System.out.println("trace 1");
		 MapList mlRealizedChanges = new MapList();
		 		 //System.out.println("trace 2");
         //MapList mlChangeActions =  changeOrder.getAffectedChangeActions(context);
		 StringList objectSelect = new StringList(3);
			objectSelect.addElement(DomainConstants.SELECT_TYPE);
			objectSelect.addElement(DomainConstants.SELECT_ID);
			objectSelect.addElement(DomainConstants.SELECT_POLICY);
			
			objectSelect.add("id");
			objectSelect.addElement("type");
			objectSelect.addElement("name");
			objectSelect.addElement("attribute[Freq]");
			objectSelect.addElement("revision");
			objectSelect.addElement("revisions");
			objectSelect.addElement("description");
			objectSelect.addElement("attribute[ELGI_BPVCompetitor]");
			objectSelect.addElement("previous.id");
			objectSelect.addElement("previous.attribute[ELGI_BPVCompetitor]");
			objectSelect.addElement("previous.revision");
			objectSelect.add("format.file.name");
			objectSelect.add("format.file.capturedfile");
			objectSelect.add("attribute[Current Version]");
			
			objectSelect.addElement("physicalid");
			String sWhere = "policy == 'Change Action'";
			Map uniqueMap = new HashMap();
			//System.out.println("objectSelect............."+objectSelect);
		//	String Message       =EnoviaResourceBundle.getProperty(context, resourceFieldId, context.getLocale(),propertyKey);
			MapList mlChangeActions = dobjCO.getRelatedObjects(context,
					"Change Action",
					"*", //DomainConstants.QUERY_WILDCARD,
					objectSelect,
					null,
					false,
					true,
					(short) 1,
					sWhere,null,
					(short)0);
		 System.out.println("mlChangeActions............."+mlChangeActions);
		 MapList mlCaRealizedChange = new MapList();
		 MapList mlProposedChanges = new MapList();
		 MapList mlNewProposedChanges = new MapList();
		 if (mlChangeActions != null && mlChangeActions.size() > 0){
					Iterator iter = mlChangeActions.iterator();
					while( iter.hasNext()){
						String sCAId = (String)((Map)iter.next()).get("id");
						ChangeAction changeAction = new ChangeAction();
						changeAction.setId(sCAId);
						mlCaRealizedChange = changeAction.getRealizedChanges(context);
						Iterator iterRealized = mlCaRealizedChange.iterator();
						while(iterRealized.hasNext()){
							Map itermap = (Map)iterRealized.next();
							String sId =(String)itermap.get("id");
							uniqueMap.put(sId,itermap);
						}
						mlRealizedChanges.addAll(mlCaRealizedChange);
						//Commented by Sathish - Starts
						mlProposedChanges = changeAction.getAffectedItems(context);
						Iterator iterProposed = mlProposedChanges.iterator();
					    while(iterProposed.hasNext()){
							Map itermap = (Map)iterProposed.next();
							String strType=(String)itermap.get("type");
							String sId =(String)itermap.get("id");
							DomainObject sObject = DomainObject.newInstance(context,sId);
							String strReqChange=(String)itermap.get("Requested Change");
							if(strReqChange.equals("For Release") && (strType.equals("CRD") || strType.equals("SpecSheet") || sObject.isKindOf(context, "Document"))){
								if(!uniqueMap.containsKey(sId)){
								mlNewProposedChanges.add(itermap);
								}
							}
						}
						System.out.println(mlNewProposedChanges);
						if(mlNewProposedChanges.size()>0){
					    mlRealizedChanges.addAll(mlNewProposedChanges);
						}
						
						//Commented by Sathish - Ends
						//check if proposed \ realized change is present
						/*ChangeAction changeActionObj = new ChangeAction().getChangeAction(context, sCAId);
						List<IProposedChanges> proposedChangesList = changeActionObj.getProposedChanges(context);
						List realizedChangeList=changeActionObj.getRealizedChanges(context);

						//System.out.println("realizedChangeList::::"+realizedChangeList);*/
						//System.out.println("mlRealizedChanges::::"+mlRealizedChanges);
					}
				}
				System.out.println("mlRealizedChanges::::"+mlRealizedChanges);
				return mlRealizedChanges;
	}
	
	public static MapList PolicyFilterRealizedChanges(Context context,MapList mlAll, String strPolicy) throws Exception{
		MapList mlFilterdata = new MapList();
		if(null!=mlAll){
			int nAll = mlAll.size();
			Map mpAll= null;
			String strAllType = null;
			String strAllPolicy = null;
			StringList strlObjects = new StringList(1);
			String strObjectId = null;
			DomainObject dobj = null;
			
			
			//Added by Sathish - Starts 
			//StringList strlObjectInfo = new StringList(2);
			//strlObjectInfo.addElement("previous.name");
			//strlObjectInfo.addElement("previous.revision");
			StringList objectSelects = new StringList();
			objectSelects.add("id");
			objectSelects.addElement("type");
			objectSelects.addElement("name");
			objectSelects.addElement("revision");
			objectSelects.addElement("revisions");
			objectSelects.addElement("description");
			objectSelects.addElement("attribute[ELGI_BPVCompetitor]");
			objectSelects.addElement("previous.id");
			objectSelects.addElement("previous.name");
			objectSelects.addElement("previous.attribute[ELGI_BPVCompetitor]");
			objectSelects.addElement("previous.revision");
			objectSelects.add("format.file.name");
			objectSelects.add("format.file.capturedfile");
			objectSelects.add("attribute[Current Version]");
			
			//Added by Sathish - Ends
			Map mpObjectInfo = null;
			for(int i=0;i<nAll;i++){
					mpAll = (Map)mlAll.get(i);
					strObjectId = (String)mpAll.get(DomainConstants.SELECT_ID);
					strAllType = (String)mpAll.get(DomainConstants.SELECT_TYPE);
					strAllPolicy = (String)mpAll.get(DomainConstants.SELECT_POLICY);
					System.out.println("strAllPolicy "+strAllPolicy);
					if(UIUtil.isNotNullAndNotEmpty(strAllType) && strPolicy.equals(strAllPolicy) && !strlObjects.contains(strObjectId)){
						dobj = DomainObject.newInstance(context,strObjectId);
						//mpObjectInfo = dobj.getInfo(context,strlObjectInfo);
						mpObjectInfo = dobj.getInfo(context,objectSelects);
						//System.out.println("mpObjectInfo::"+mpObjectInfo);
						mpAll.putAll(mpObjectInfo);
						mlFilterdata.add(mpAll);
						strlObjects.addElement(strObjectId);
					}
			}
		}
		return mlFilterdata;
		
	}
	
	public static MapList typeFilterRealizedChanges(Context context,MapList mlAll, String strType) throws Exception{
		MapList mlFilterdata = new MapList();
		if(null!=mlAll){
			int nAll = mlAll.size();
			Map mpAll= null;
			String strAllType = null;
			StringList strlObjects = new StringList(1);
			String strObjectId = null;
			DomainObject dobj = null;
			
			
			//Added by Sathish - Starts 
			//StringList strlObjectInfo = new StringList(2);
			//strlObjectInfo.addElement("previous.name");
			//strlObjectInfo.addElement("previous.revision");
			StringList objectSelects = new StringList();
			objectSelects.add("id");
			objectSelects.addElement("type");
			objectSelects.addElement("name");
			objectSelects.addElement("revision");
			objectSelects.addElement("revisions");
			objectSelects.addElement("description");
			objectSelects.addElement("attribute[ELGI_BPVCompetitor]");
			objectSelects.addElement("previous.id");
			objectSelects.addElement("previous.name");
			objectSelects.addElement("previous.attribute[ELGI_BPVCompetitor]");
			objectSelects.addElement("previous.revision");
			objectSelects.add("format.file.name");
			objectSelects.add("format.file.capturedfile");
			objectSelects.add("format.file.format");
			objectSelects.add("attribute[Current Version]");
			objectSelects.add("attribute[SpecUnit]");
			objectSelects.add("attribute[ProductModels]");
			objectSelects.add("attribute[Voltage]");
			objectSelects.add("attribute[Freq]");
			objectSelects.add("attribute[SkidorTrolley]");
			objectSelects.add("attribute[EngineModel]");
			DomainConstants.MULTI_VALUE_LIST.add("format.file.format");
			DomainConstants.MULTI_VALUE_LIST.add("format.file.capturedfile");
			//Added by Sathish - Ends
			
			
			
			Map mpObjectInfo = null;
			for(int i=0;i<nAll;i++){
					mpAll = (Map)mlAll.get(i);
					strObjectId = (String)mpAll.get(DomainConstants.SELECT_ID);
					strAllType = (String)mpAll.get(DomainConstants.SELECT_TYPE);
					if(UIUtil.isNotNullAndNotEmpty(strAllType) && strType.equals(strAllType) && !strlObjects.contains(strObjectId)){
						dobj = DomainObject.newInstance(context,strObjectId);
						mpObjectInfo = dobj.getInfo(context,objectSelects);
						if("SpecSheet".equalsIgnoreCase(strType))
						{
							StringList filepathlist=dobj.getInfoList(context,"format.file.capturedfile");
							mpObjectInfo.put("format.file.capturedfile",filepathlist);
						}
						System.out.println("mpObjectInfo::"+mpObjectInfo);
						mpAll.putAll(mpObjectInfo);
						mlFilterdata.add(mpAll);
						strlObjects.addElement(strObjectId);
					}
			}
		}
		System.out.println("mlFilterdata122333444444444444444::"+mlFilterdata);
		DomainConstants.MULTI_VALUE_LIST.remove("format.file.format");
		DomainConstants.MULTI_VALUE_LIST.remove("format.file.capturedfile");
		return mlFilterdata;
		
	}
	
	
	public void testCapturefile(Context context, String args[])throws Exception
	{
		DomainObject dobj = null;
		dobj = DomainObject.newInstance(context,"17009.27586.41824.15281");
		Map mpObjectInfo = null;
		
		
		StringList objectSelects = new StringList();
			objectSelects.add("id");
			objectSelects.addElement("type");
			objectSelects.addElement("name");
			objectSelects.addElement("revision");
			objectSelects.addElement("revisions");
			objectSelects.addElement("description");
			objectSelects.addElement("attribute[ELGI_BPVCompetitor]");
			objectSelects.addElement("previous.id");
			objectSelects.addElement("previous.attribute[ELGI_BPVCompetitor]");
			objectSelects.addElement("previous.revision");
			objectSelects.add("format.file.name");
			//objectSelects.add("format.file.capturedfile");
			objectSelects.add("format.file.format");
			objectSelects.add("attribute[Current Version]");
			objectSelects.add("attribute[SpecUnit]");
			objectSelects.add("format.file.locationfile[singanallur]");
			
			
			DomainConstants.MULTI_VALUE_LIST.add("format.file.format");
			DomainConstants.MULTI_VALUE_LIST.add("format.file.capturedfile");
		
		mpObjectInfo = dobj.getInfo(context,objectSelects);
		System.out.println("mpObjectInfo::"+mpObjectInfo);
		StringList filepathlist=dobj.getInfoList(context,"format.file.capturedfile");
		
		System.out.println("filepathlist:::::>"+filepathlist);
		mpObjectInfo.put("format.file.capturedfile",filepathlist);
		System.out.println("mpObjectInfo::"+mpObjectInfo);
		return;
	}
	public int obsoleteCRDinCDOC(Context context, String args[])throws Exception
	{
		String sObjectId = args[0];
		Connection connection = null;
		ResultSet rs = null;
		PreparedStatement pst = null;
		String tpl = "";
		String tpl_desc = "";
		String prod_group = "";
		String country = "";
		String voltage = "";
		String phase = "";
		String prod_segment = "";
		String prod_series = "";
		String cooling_type = "";
		String feature_variant = "";
		String model_variant = "";
		String power_variant = "";
		String pressure_variant = "";
		String lube_type = "";
		String mount_type = "";
		String drive_type = "";
		String cfm = "";
		String cfm_uom = "";
		String power = "";
		String power_uom = "";
		String mkt_seg = "";
		String loco_seg = "";
		String tpl_rev = "";
		String pressures = "";
		String pr_uom = "";
		String efdate = "";
		String tplno = "";
		String tplrev = "";
		String sQuery = "";
		String exp_date = "";
		String prodsegment = "",productgrouptype="";
		int iResult = 0;
		boolean bDataExists = false;
		DomainObject dobj = null;
		Map mapCRInfo = null;
		Map mpObjectInfo = null;
		String eMail = "",empName ="",empCode="",crName = "",effDate="";
		SimpleDateFormat inputFormat = new SimpleDateFormat("MM/dd/yyyy hh:mm:ss a");
        SimpleDateFormat outputFormat = new SimpleDateFormat("dd/MM/yyyy");
		
		try{
			
			String sCRDid = getConnectedChanges(context, sObjectId);
			//String sCRDid = "17009.27586.14236.63094"; //This is Change Request ID
			//String sCRDid = MqlUtil.mqlCommand(context,"print bus "+sObjectId+" select from[ELGI_CR Document].to.id dump");
			StringList stlObjectSelects=new StringList();
			stlObjectSelects.addElement("id");
		    stlObjectSelects.addElement("attribute[Employee Name]");
			stlObjectSelects.addElement("attribute[Employee Email ID]");
			stlObjectSelects.addElement("attribute[Employee Code]");
			stlObjectSelects.addElement("attribute[Effectivity Date]");
			stlObjectSelects.addElement("name");
			if(!sCRDid.isEmpty()){
		    dobj = DomainObject.newInstance(context,sCRDid);
		    mapCRInfo = dobj.getInfo(context, stlObjectSelects);
		    eMail = (String)mapCRInfo.get("attribute[Employee Email ID]");
		    empName = (String)mapCRInfo.get("attribute[Employee Name]");
		    empCode = (String)mapCRInfo.get("attribute[Employee Code]");
			effDate = (String)mapCRInfo.get("attribute[Effectivity Date]");
			exp_date = getDayBeforeEffectivityDate(effDate);
			Date date = inputFormat.parse(effDate);
            effDate = outputFormat.format(date);
            effDate = "TO_DATE('" + effDate + "','DD/MM/YYYY')";
		    crName = (String)mapCRInfo.get("name");
		    System.out.println(eMail+empName+empCode+crName+effDate);
			}
			connection = getDBConnection();
		    dobj = DomainObject.newInstance(context,sObjectId);
		  
		    StringList objectSelects = new StringList();
			
			objectSelects.add("id");
			objectSelects.addElement("type");
			objectSelects.addElement("name");
			objectSelects.addElement("revision");
			objectSelects.addElement("description");
			objectSelects.addElement("attribute[Elgi_ProductSegment]");
			objectSelects.add("attribute[Elgi_Country]");
			objectSelects.add("attribute[Elgi_DriveType]");
			objectSelects.add("attribute[Elgi_LubType]");
			objectSelects.add("attribute[Elgi_LocoSegment]");
			objectSelects.add("attribute[Elgi_FeatureVariant]"); 
			objectSelects.add("attribute[Elgi_PowerVariant]");
			objectSelects.add("attribute[Elgi_ModelVariant]");
			objectSelects.add("attribute[Elgi_MountingType]");
			objectSelects.add("attribute[Elgi_PressureVariant]");
			objectSelects.add("attribute[Product Group Type]");
			objectSelects.add("attribute[Elgi_MarketSegment]");
			objectSelects.add("attribute[Elgi_CoolingType]");
			objectSelects.add("attribute[Elgi_PhaseVariant]");
			objectSelects.add("attribute[Elgi_ProductSegment]");
			objectSelects.add("attribute[Elgi_ProductSeries]");
			objectSelects.add("attribute[Search Key II]");
			
			mpObjectInfo = dobj.getInfo(context,objectSelects);
			tplno = (String)mpObjectInfo.get("attribute[Search Key II]");
			tplrev = (String)mpObjectInfo.get("revision");
			prodsegment = (String)mpObjectInfo.get("attribute[Elgi_ProductSegment]");
			productgrouptype = (String)mpObjectInfo.get("attribute[Product Group Type]");
			
		    if(prodsegment.contains("DIESEL POWERED ROTARY SCREW") && productgrouptype.contains("DPSAC"))
			{
			bDataExists = executeQuery(connection, "select * from "+DPSAC_ATTRIBUTE_TABLE+" where tpl like '%"+tplno+"%' and tpl_rev like '%"+tplrev+"%'");
			sQuery = "select * from "+DPSAC_ATTRIBUTE_TABLE+" where tpl like '%"+tplno+"%'";
			ATTRIBUTE_TABLE = DPSAC_ATTRIBUTE_TABLE;
			}else{
		    bDataExists = executeQuery(connection, "select * from "+ATTRIBUTE_TABLE+" where tpl like '%"+tplno+"%' and tpl_rev like '%"+tplrev+"%'");
			sQuery = "select * from "+ATTRIBUTE_TABLE+" where tpl like '%"+tplno+"%'";
			}
			if(bDataExists){
				pst = connection.prepareStatement(sQuery);
			    rs = pst.executeQuery();
				System.out.println("rs:::::::::::::::"+rs);
				while (rs.next()) {
						tpl = rs.getString("tpl");              
						tpl_desc = rs.getString("tpl_desc");         
						prod_group = rs.getString("prod_group");       
						country = rs.getString("country");         
						voltage = rs.getString("voltage");          
						phase = rs.getString("phase");            
						prod_segment = rs.getString("prod_segment");     
						prod_series = rs.getString("prod_series");      
						cooling_type = rs.getString("cooling_type");     
						feature_variant = rs.getString("feature_variant");  
						model_variant = rs.getString("model_variant");    
						power_variant = rs.getString("power_variant");    
						pressure_variant = rs.getString("pressure_variant"); 
						lube_type = rs.getString("lube_type");        
						mount_type = rs.getString("mount_type");       
						drive_type = rs.getString("drive_type");       
						cfm = rs.getString("cfm");              
						cfm_uom = rs.getString("cfm_uom");          
						power = rs.getString("power");            
						power_uom = rs.getString("power_uom");        
						mkt_seg = rs.getString("mkt_seg");          
						loco_seg = rs.getString("loco_seg");         
						tpl_rev = rs.getString("tpl_rev");          
						pressures = rs.getString("pressures");        
						pr_uom = rs.getString("pr_uom");           
						efdate = effDate;           
						//String entry_date = rs.getString("entry_date");
						bDataExists = executeQuery(connection, "select * from "+crd_attribs_obsolete+" where tpl like '%"+tpl+"%' and tpl_rev like '%"+tpl_rev+"%'");
						if(!bDataExists){
						executeUpdate(connection, "INSERT INTO "+crd_attribs_obsolete+"(tpl,tpl_desc,prod_group,country,voltage,phase,prod_segment,prod_series,cooling_type,feature_variant,model_variant,power_variant,pressure_variant,lube_type,mount_type,drive_type,cfm,cfm_uom,power,power_uom,mkt_seg,loco_seg,tpl_rev,pressures,pr_uom,efdate,emp_name,emp_code,emp_mail,cr_name) VALUES ('"+tpl+"','"+tpl_desc+"','"+prod_group+"','"+country+"','"+voltage+"','"+phase+"','"+prod_segment+"','"+prod_series+"','"+cooling_type+"','"+feature_variant+"','"+model_variant+"','"+power_variant+"','"+pressure_variant+"','"+lube_type+"','"+mount_type+"','"+drive_type+"','"+cfm+"','"+cfm_uom+"','"+power+"','"+power_uom+"','"+mkt_seg+"','"+loco_seg+"','"+tpl_rev+"','"+pressures+"','"+pr_uom+"',"+efdate+",'"+empName+"','"+empCode+"','"+eMail+"','"+crName+"')");	
                        }
						
                        //String query="update "+ATTRIBUTE_TABLE+" set exp_date ='"+exp_date+"' where tpl like '%"+tpl+"%' and (exp_date IS NULL or exp_date='"+exp_date+"')";
			            //int iRowsAffected = executeUpdate(connection, query);						
			}
			}
			//}
		   iResult = 0;
		}catch(Exception ex){
			ex.printStackTrace();
			iResult = 1;
		}finally{
			try
			{
				if (connection != null && !connection.isClosed())
				{
					connection.setAutoCommit(true);
					connection.close();
					writeToFile(DETAILED_REPORT_PATH, "Close Connection To CRD DB Successs", true);
				}
				//ContextUtil.popContext(context);
			}
			catch(Exception ex)
			{
				${CLASS:emxContextUtil}.mqlNotice(context,"Error while closing connection to CRD DB :"+ex.getMessage());
			}
		}
		return iResult;
	}
	
	public Connection getDBConnection() {
		Connection conn = null;
		try {
			Class.forName("org.postgresql.Driver");
			conn = DriverManager.getConnection("jdbc:postgresql://192.168.221.68:5432/crd", "plm", "crd247");
			conn.setAutoCommit(true);
		}

		catch (ClassNotFoundException ex) {
			System.out.println("notice Failed to load driver:" + ex.getMessage());
		} catch (SQLException sqlex) {
			System.out.println("notice Failed to connect to CRD DataBase:" + sqlex.getMessage());
		} catch (Exception e) {
			e.printStackTrace();
		}
		return conn;
	}
	
	public String getConnectedChanges(Context context, String strObjectId) throws Exception {
	BusinessObject busObjePart = new BusinessObject(strObjectId) ;
	List lBusoBject = new ArrayList(); 
	lBusoBject.add(busObjePart);
	BusinessObject busChangeAction = null;
	String strChangeActionID = "";
	DomainObject domChangeAction = null;
	Map mapCAInfo = null;
	
	String sCRid = "";

	String physicalId = new DomainObject(strObjectId).getInfo(context, "physicalid");
	List<String> lObjectId = new ArrayList();
	lObjectId.add(physicalId);


	MapList realizedCAMapList =new MapList();
		MapList proposedCAMapList =new MapList();
		StringList stlObjectSelects=new StringList();
		stlObjectSelects.addElement("id");
		stlObjectSelects.addElement("relationship[Change Action].from[Change Request].id");
		  
		ChangeActionFactory factory = new ChangeActionFactory();
		IChangeActionServices changeAction = factory.CreateChangeActionFactory();
     
	    Map<String,Map<IChangeAction,List<IOperation>>> mapPrposedOperationAndCa = changeAction.getProposedOperationAndChangeActionFromIdList(context,lObjectId);
		Map<String, Map<IChangeAction, List<IRealizedChange>>> mapRealizedAndCaLinked = changeAction.getRealizedAndCaFromListObjects(context, lBusoBject, false, true, true);
	    for(Entry<String, Map<IChangeAction, List<IOperation>>> mapOutput : mapPrposedOperationAndCa.entrySet()){
		for(Entry<IChangeAction,List<IOperation>> mapOutput2: mapOutput.getValue().entrySet()){
			List<IOperation> proposedList = mapOutput2.getValue();
				IChangeAction iChangeAction = mapOutput2.getKey();
				// just check if it's attached as realized
				if(iChangeAction!= null){
				for(int index=0;index<proposedList.size();index++) {
					Map<String, String> proposedCAMap = new HashMap<String, String>();
					IOperation iOpreration = proposedList.get(index);
					String strOperationName = iOpreration.getOperationName();
					String strTargetedStatus = "";
					if(ActivitiesOperationConstants.operation_ChangeStatus.equalsIgnoreCase(strOperationName))
					strTargetedStatus = iOpreration.getTargetStatus();
					String strRequestedChange = ChangeAction.getRequestedChangeFromOperationAndTargetedState(context, strOperationName, strTargetedStatus);
					if(strRequestedChange.equals("For Obsolescence")){
					    busChangeAction =  iChangeAction.getCaBusinessObject();
						strChangeActionID = busChangeAction.getObjectId();
						domChangeAction = new DomainObject(strChangeActionID);
					    mapCAInfo = domChangeAction.getInfo(context, stlObjectSelects);
						sCRid =(String)mapCAInfo.get("relationship[Change Action].from[Change Request].id");
						break;
					}
				}
			}
			}
		}

		for(Entry<String, Map<IChangeAction,List<IRealizedChange>>> mapOutput : mapRealizedAndCaLinked.entrySet()){
			for(Entry<IChangeAction,List<IRealizedChange>> mapOutput2: mapOutput.getValue().entrySet()){
				List<IRealizedChange> realizedList = mapOutput2.getValue();
				IChangeAction iChangeAction = mapOutput2.getKey();
			Map<String, String> realizedCAMap = new HashMap<String, String>();
				if(iChangeAction!= null){
					busChangeAction =  iChangeAction.getCaBusinessObject();
					strChangeActionID = busChangeAction.getObjectId();
					String strRequestedChange = new ChangeAction().getReaquestedChangeForRealizedFromChangeAction(context, strObjectId, strChangeActionID);
				    if(strRequestedChange.equals("For Obsolescence")){
				    	busChangeAction =  iChangeAction.getCaBusinessObject();
					    strChangeActionID = busChangeAction.getObjectId();
						domChangeAction = new DomainObject(strChangeActionID);
						mapCAInfo = domChangeAction.getInfo(context, stlObjectSelects);
				    	sCRid =(String)mapCAInfo.get("relationship[Change Action].from[Change Request].id");
						break;
					}
				}			
			}
		}
	return sCRid;
}

}
























