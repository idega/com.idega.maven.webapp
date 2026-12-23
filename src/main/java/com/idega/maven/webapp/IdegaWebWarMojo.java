package com.idega.maven.webapp;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Enumeration;
import java.util.Iterator;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

import org.apache.commons.io.IOUtils;
import org.apache.maven.artifact.Artifact;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.project.MavenProject;

import com.idega.util.CoreConstants;
import com.idega.util.CustomConfigMerger;
import com.idega.util.FacesConfigMerger;
import com.idega.util.FileUtil;
import com.idega.util.UrlRewriteConfigMerger;
import com.idega.util.WebXmlMerger;
import com.idega.util.XMLWebserviceConfigurationTool;

/**
 * Build the necessary things up in an idegaweb webapp
 *
 * @author <a href="evenisse@apache.org">Emmanuel Venisse</a>
 * @version $Id: IdegaWebWarMojo.java,v 1.6 2007/04/22 15:19:35 tryggvil Exp $
 * @goal war
 * @phase package
 * @requiresDependencyResolution runtime
 * @requiresDependencyCollection runtime
 */
public class IdegaWebWarMojo extends WarMojo {

	private static final String WEB_INF = "WEB-INF";

    /**
     * @parameter
     */
	private boolean extractResources = false;

//	/**
//	 * The current repository/network configuration of Maven.
//	 *
//	 * @parameter default-value="${repositorySystemSession}"
//	 * @readonly
//	 */
//	private RepositorySystemSession repoSession;

	public IdegaWebWarMojo() {}

	@Override
	public void execute() throws MojoExecutionException{

    	createWebXml();
    	createFacesConfig();
    	createCustomConfig();
    	createUrlRewriteConfig();
    	try {
			createJAXConfig();
		} catch (IOException e) {
			new MojoExecutionException("Error creating sun-jaxws.xml file: ", e);
		}

    	Set<Artifact> artifacts =  getProject().getDependencyArtifacts();
    	ArrayList<File> files = new ArrayList<File>(artifacts.size());
    	for(Artifact artifact : artifacts){
    		String id = artifact.getArtifactId();
	    	if(!id.startsWith("com.idega") && !id.startsWith("is.idega")){
				continue;
			}
    		files.add(artifact.getFile());
    	}
    	exctactResourcesFromJars(files);


    	super.execute();

    	exctactResourcesFromJars();//Unable to resolve transitive dependencies with maven 2 so for local files need to run this again
		compileDependencyList();
		mergeCustomizedFacesConfigs();
		mergeCustomConfigs();
    	mergeWebInf();
    	mergeUrlRewriteConfigs();
    	mergeXMLWebserviceConfig();

    	cleanup();
    }

	private File getCustomConfigFile() {
		return new File(getWebInfDirectory(), "config.xml");
	}

	private void createCustomConfig() {
		File config = getCustomConfigFile();
		if (config.exists()) {
			return;
		}

		try {
			config.createNewFile();

			StringBuffer buf = new StringBuffer();
			buf.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>");
			buf.append("\n<config>\n");
			buf.append("\n</config>\n");

			PrintWriter writer = new PrintWriter(config, "UTF-8");
			writer.write(buf.toString());
			writer.close();
		} catch (IOException e) {
			e.printStackTrace();
		}
	}

	private void cleanup() {
		if(!isExtractResources()){
			//delete the idegaweb bundle dirs:
			File bundlesDir = getAndCreatePrivateBundlesDir();
			FileUtil.deleteFileAndChildren(bundlesDir);
		}
	}

	private void createWebXml() {
		File webXml = getWebXmlFile();
		createWebXml(webXml);
	}

	private void createFacesConfig() {
		File facesCfg = getFacesConfigFile();
		createFacesConfig(facesCfg);
	}

	private void createUrlRewriteConfig() {
		File urlRewriteCfg = getUrlRewriteConfigFile();
		createUrlRewriterConfig(urlRewriteCfg);
	}

	private void createWebXml(File webXml) {
		if(!webXml.exists()){
			try {
				webXml.createNewFile();

				StringBuffer buf = new StringBuffer();

				buf.append("<web-app version=\"3.0\" xmlns=\"http://java.sun.com/xml/ns/javaee\" xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\" xsi:schemaLocation=\"http://java.sun.com/xml/ns/javaee http://java.sun.com/xml/ns/javaee/web-app_3_0.xsd\">\n");
				buf.append("<display-name>Idega Web application: ePlatform</display-name>\n");

				buf.append("\n<!-- MODULE:BEGIN com.idega.springframework 0.0 -->\n");
				buf.append("\n<!-- MODULE:END com.idega.springframework 0.0 -->\n");

				buf.append("\n<!-- MODULE:BEGIN org.apache.myfaces 0.0 -->\n");
				buf.append("\n<!-- MODULE:END org.apache.myfaces 0.0 -->\n");

				buf.append("\n<!-- MODULE:BEGIN com.idega.core 0.0 -->\n");
				buf.append("\n<!-- MODULE:END com.idega.core 0.0 -->\n");

				buf.append("\n<!-- MODULE:BEGIN com.idega.faces 0.0 -->\n");
				buf.append("\n<!-- MODULE:END com.idega.faces 0.0 -->\n");

				buf.append("\n<!-- MODULE:BEGIN org.apache.axis 0.0 -->\n");
				buf.append("\n<!-- MODULE:END org.apache.axis 0.0 -->\n");

				buf.append("\n</web-app>\n");


				PrintWriter writer = new PrintWriter(webXml, "UTF-8");
				writer.write(buf.toString());
				writer.close();

			} catch (IOException e) {
				e.printStackTrace();
			}
		}
	}

	private void createFacesConfig(File facesCfg) {
		if(!facesCfg.exists()){
			try {
				facesCfg.createNewFile();

				String xmlHeader = "<?xml version='1.0' encoding='UTF-8'?>\n\n";

				StringBuffer buf = new StringBuffer(xmlHeader);
				buf.append("<faces-config xmlns=\"http://java.sun.com/xml/ns/javaee\" xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\" xsi:schemaLocation=\"http://java.sun.com/xml/ns/javaee http://java.sun.com/xml/ns/javaee/web-facesconfig_1_2.xsd\" version=\"1.2\">")
				.append("<!-- empty -->")
				.append("\n</faces-config>\n");

				PrintWriter writer = new PrintWriter(facesCfg, "UTF-8");
				writer.write(buf.toString());
				writer.close();
			} catch (IOException e) {
				e.printStackTrace();
			}
		}
	}

	/**
	 * 
	 * <p>TODO</p>
	 * @param file
	 * @throws IOException
	 */
	private void createJAXConfig() throws IOException {
		File file = new File(getWebInfDirectory(), XMLWebserviceConfigurationTool.FILENAME);
		if(!file.exists()){
			StringBuffer content = new StringBuffer();
			content.append(XMLWebserviceConfigurationTool.XML_HEADER);
			content.append("<endpoints xmlns=\"http://java.sun.com/xml/ns/jax-ws/ri/runtime\" version=\"2.0\">\n");
			content.append("<!-- empty -->");
			content.append("\n</endpoints>\n");

			file.createNewFile();

			PrintWriter writer = new PrintWriter(file, CoreConstants.ENCODING_UTF8);
			writer.write(content.toString());
			writer.close();
		}
	}

	private void createUrlRewriterConfig(File urlRewriterCfg) {
		if(!urlRewriterCfg.exists()){
			try {

				urlRewriterCfg.createNewFile();

				StringBuffer buf = new StringBuffer();

				// take initial urlrewrite file from the application if one exists
				File applicationUrlRewrite = new File("WEB-INF/urlrewrite.xml");
				if (applicationUrlRewrite.exists()) {
					buf.append(IOUtils.toString(new FileInputStream(applicationUrlRewrite)));

				} else {
					buf
						.append("<?xml version='1.0' encoding='UTF-8'?>\n\n")
						.append("<urlrewrite>\n")
						.append("<!-- empty -->\n")
						.append("</urlrewrite>\n");
				}

				PrintWriter writer = new PrintWriter(urlRewriterCfg, "UTF-8");
				writer.write(buf.toString());
				writer.close();

			} catch (IOException e) {
				e.printStackTrace();
			}
		}
	}

	private void exctactResourcesFromJars() {
		File libDir = getLibDirectory();
		File[] jarfiles = libDir.listFiles();
		exctactResourcesFromJars(Arrays.asList(jarfiles));
	}
	private void exctactResourcesFromJars(Collection<File> jarfiles) {
		for (File fJarFile : jarfiles) {
			String name = "";
			try (JarFile jarFile = new JarFile(fJarFile)) {
				Enumeration<JarEntry> entries = jarFile.entries();
				while (entries.hasMoreElements()) {
					JarEntry entry = entries.nextElement();
					name = entry.getName();
					//if(name.startsWith("properties")||name.startsWith("jsp")||name.startsWith("WEB-INF")||name.startsWith("resources")){
					if(extractResourceFromJar(name)){

						File file;
						if(name.startsWith("properties") || name.startsWith("jsp") || name.startsWith("WEB-INF")) {
							file = new File(getAndCreatePrivateBundleDir(fJarFile), name);
						}
						else if(name.startsWith("resources") || name.startsWith("facelets")){
							file = new File(getAndCreatePublicBundleDir(fJarFile), name);
						}

						else {
							// No bundle destination for this classpath resource.
							continue;
						}
						if(entry.isDirectory()){
							file.mkdirs();
						}
						else{
							String path = file.getAbsolutePath();
							if ((path != null)&&(path.length()>0))
							{	
								
								if (path.lastIndexOf(File.separator)>0){
									path = path.substring(0, path.lastIndexOf(File.separator));
									new File(path).mkdirs();
								}
							}
							file.createNewFile();
							try (InputStream inStream = jarFile.getInputStream(entry);
									FileOutputStream outStream = new FileOutputStream(file)) {
								IOUtils.copy(inStream, outStream);
							}

						}
					}
				}
			} catch (IOException e) {
				e.printStackTrace();
				System.out.println(name);
			}

		}
	}

	protected boolean extractResourceFromJar(String name){
		// Leave dependency resources such as Google's google.p12 inside their JAR.
		// Only private bundle paths have a destination for PKCS#12 files.
		if (name.endsWith(".p12")) {
			return (name.startsWith("WEB-INF/") || name.startsWith("properties/") || name.startsWith("jsp/"))
					&& !name.contains("/../") && name.indexOf('\\') < 0;
		}

		if (isExtractResources()) {
			if (
				name.startsWith("resources/style") ||
				name.startsWith("resources/javascript") ||
				name.startsWith("facelets")
			) {
				return true;
			}
		}

		if (
			name.equals("WEB-INF/") ||
			name.equals("WEB-INF/web.xml") ||
			name.equals("WEB-INF/customized-faces-config.xml") ||
			name.equals("WEB-INF/config.xml") ||
			name.equals("WEB-INF/urlrewrite.xml") ||
			name.equals(XMLWebserviceConfigurationTool.PATH.substring(1))
		) {
			return true;
		}

		return false;
	}

    private void compileDependencyList() {
        //File libDirectory = new File( webappDirectory, WEB_INF + "/lib" );
        //File tldDirectory = new File( webappDirectory, WEB_INF + "/tld" );
        //File webappClassesDirectory = new File( webappDirectory, WEB_INF + "/classes" );

    	MavenProject project = getProject();
        if(project!=null){

        @SuppressWarnings("unchecked")
		Set<Artifact> artifacts = project.getArtifacts();

        for ( Iterator<Artifact> iter = artifacts.iterator(); iter.hasNext(); )
        {
            Artifact artifact = iter.next();

            // TODO: utilise appropriate methods from project builder
            // TODO: scope handler
            // Include runtime and compile time libraries
            if ( !Artifact.SCOPE_PROVIDED.equals( artifact.getScope() ) &&
                !Artifact.SCOPE_TEST.equals( artifact.getScope() ) )
            {
                String type = artifact.getType();
                if ( "tld".equals( type ) )
                {
                    //FileUtils.copyFileToDirectory( artifact.getFile(), tldDirectory );
                		getLog().debug( "Getting artifact "+artifact.getArtifactId()+" of type " + type + " for WEB-INF/lib" );
                }
                else if ( "jar".equals( type ) || "ejb".equals( type ) || "ejb-client".equals( type ) )
                {
                    //FileUtils.copyFileToDirectory( artifact.getFile(), libDirectory );
                		getLog().debug( "Getting artifact "+artifact.getArtifactId()+" of type " + type + " for WEB-INF/lib" );
                }
                else
                {
                    getLog().debug( "Skipping artifact of type " + type + " for WEB-INF/lib" );
                }
            }

        }
        }
        else{
        		getLog().debug("compileDependencyList() project is null");
        }
	}

	private void mergeWebInf() {
   		WebXmlMerger merger = new WebXmlMerger();
   		merger.setBundlesFolder(getAndCreatePrivateBundlesDir());
   		merger.setOutputFile(getWebXmlFile());
   		merger.addMergeInSourceFile(new File("WEB-INF/web.xml"), "self");
		merger.process();
	}

	private void mergeXMLWebserviceConfig() {
		XMLWebserviceConfigurationTool tool = new XMLWebserviceConfigurationTool();
   		tool.setBundlesFolder(getAndCreatePrivateBundlesDir());
   		tool.setOutputFile(new File(getWebInfDirectory(), XMLWebserviceConfigurationTool.FILENAME));
   		tool.addMergeInSourceFile(new File(XMLWebserviceConfigurationTool.PATH), "self");
		tool.process();
	}

	private void mergeCustomizedFacesConfigs() {
		FacesConfigMerger merger = new FacesConfigMerger();
		merger.setBundleFilePath("/WEB-INF/customized-faces-config.xml");
    	merger.setBundlesFolder(getAndCreatePrivateBundlesDir());
    	merger.setOutputFile(getFacesConfigFile());
		merger.process();
	}

	private void mergeCustomConfigs() {
		CustomConfigMerger merger = new CustomConfigMerger();
		merger.setBundleFilePath("/WEB-INF/config.xml");
    	merger.setBundlesFolder(getAndCreatePrivateBundlesDir());
    	merger.setOutputFile(getCustomConfigFile());
		merger.process();
	}

	private File getWebInfDirectory() {
		File webInf = new File( getWebappDirectory(), WEB_INF  );
		if(!webInf.exists()){
			webInf.mkdirs();
		}
		return webInf;
	}


	private void mergeUrlRewriteConfigs() {
		UrlRewriteConfigMerger merger = new UrlRewriteConfigMerger();
		merger.setBundleFilePath("/WEB-INF/urlrewrite.xml");
    	merger.setBundlesFolder(getAndCreatePrivateBundlesDir());
    	merger.setOutputFile(getUrlRewriteConfigFile());
		merger.process();
	}


	private File getWebXmlFile() {
		File file = new File(getWebInfDirectory(),"web.xml");
		/*if(!file.exists()){
			try {
				file.createNewFile();
			} catch (IOException e) {
				// TODO Auto-generated catch block
				e.printStackTrace();
			}
		}*/
		return file;
	}

	private File getFacesConfigFile() {
		File file = new File(getWebInfDirectory(), "faces-config.xml");
		return file;
	}

	private File getUrlRewriteConfigFile() {
		File file = new File(getWebInfDirectory(), "urlrewrite.xml");
		return file;
	}

	private File getLibDirectory() {
		File libDirectory = new File(getWebInfDirectory(), "lib" );
		return libDirectory;
	}
	private File getAndCreatePrivateIdegawebDir(){
		File idegawebDir = new File( getWebInfDirectory(), "idegaweb");
		if(!idegawebDir.exists()){
			idegawebDir.mkdir();
		}
		return idegawebDir;
	}

	private File getAndCreatePrivateBundlesDir(){
		File bundlesDir = new File( getAndCreatePrivateIdegawebDir(), "bundles");
		if(!bundlesDir.exists()){
			bundlesDir.mkdir();
		}
		return bundlesDir;
	}

	private File getAndCreatePrivateBundleDir(File bundleJar){
		String bundleFolderName = getBundleFolderName(bundleJar);
		File bundlesDir = new File( getAndCreatePrivateBundlesDir(), bundleFolderName);
		if(!bundlesDir.exists()){
			bundlesDir.mkdir();
			getLog().info("Extracting to bundle folder: "+bundlesDir.toURI());
		}
		return bundlesDir;
	}

	private String getBundleFolderName(File bundleJarFile){
		String jarName = bundleJarFile.getName();
		String bundleIdentifier = jarName.substring(0,jarName.indexOf("-"));
		String bundleFolderName = bundleIdentifier+".bundle";
		return bundleFolderName;
	}

	private File getAndCreatePublicBundlesDir(){
		File bundlesDir = new File( getAndCreatePublicIdegawebDir(), "bundles");
		if(!bundlesDir.exists()){
			bundlesDir.mkdir();
		}
		return bundlesDir;
	}

	private File getAndCreatePublicIdegawebDir(){
		File idegawebDir = new File( getWebappDirectory(), "idegaweb");
		if(!idegawebDir.exists()){
			idegawebDir.mkdir();
		}
		return idegawebDir;
	}

	private File getAndCreatePublicBundleDir(File bundleJar){
		String bundleFolderName = getBundleFolderName(bundleJar);
		File bundlesDir = new File( getAndCreatePublicBundlesDir(), bundleFolderName);
		if(!bundlesDir.exists()){
			bundlesDir.mkdir();
			getLog().info("Extracting to bundle folder: "+bundlesDir.toURI());
		}
		return bundlesDir;
	}

	public boolean isExtractResources() {
		return extractResources;
	}

	public void setExtractResources(boolean extractResources) {
		this.extractResources = extractResources;
	}


	public static void main(String[] args) throws Exception{

		IdegaWebWarMojo mojo = new IdegaWebWarMojo();
		File webXML = new File("/tmp/web.xml");
		//if(!webXML.exists()){
		//	webXML.createNewFile();
		//}
		mojo.createWebXml(webXML);
	}
}
