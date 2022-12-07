JC = javac
CLASSPATH = $(DIR_OUT):$(shell printf %s: $(DIR_LIB)/**/*.jar).
JCFLAGS = -d $(DIR_OUT) -sourcepath $(DIR_SRC) -classpath $(CLASSPATH)

DIR_SRC := ./src
DIR_OUT := ./out
DIR_LIB := ./lib

SRC_FILES := $(shell find $(DIR_SRC) -name "*.java")
CLASS_FILES := $(patsubst %.java, $(DIR_OUT)/%.class, $(SRC_FILES:$(DIR_SRC)/%=%))

########################################

.PHONY: all run-name-node run-data-node

all: $(CLASS_FILES)

run-dfs-client: $(DIR_OUT)/mw/dfsclient/MWDFSClient.class
	java -classpath $(CLASSPATH) mw.dfsclient.MWDFSClient http://[::]/60998

run-name-node: $(DIR_OUT)/mw/dfsclient/MWNameNode.class
	java -classpath $(CLASSPATH) mw.dfsclient.MWNameNode

run-data-node:
	java -classpath $(CLASSPATH):mwdatanode.jar mw.datanode.MWDataNode $(ARGS)

#run-cloud-controller: $(DIR_OUT)/mw/hybridcloud/MWCloudController.class
#	java -classpath $(CLASSPATH) mw.hybridcloud.MWCloudController

# run-tweet-provider: $(DIR_OUT)/mw/hybridcloud/MWTweetProvider.class
#	java -classpath $(CLASSPATH) mw.hybridcloud.MWTweetProvider tweets.dump

# run-registry-client: $(DIR_OUT)/mw/client/MWRegistryClient.class
#	java -classpath $(CLASSPATH) mw.client.MWRegistryClient

#run-webservice-client: $(DIR_OUT)/mw/client/MWWebServiceClient.class
#	java -classpath $(CLASSPATH) mw.client.MWWebServiceClient

#run-path-server: $(DIR_OUT)/mw/path/MWPathServer.class
#	java -classpath $(CLASSPATH) mw.path.MWPathServer

$(DIR_OUT)/%.class: $(DIR_SRC)/%.java
	$(JC) $(JCFLAGS) $<



.PHONY: clean info
clean:
	-rm -r $(DIR_OUT)
info:
	$(info CLASSPATH:)
	$(info $(CLASSPATH))
	$(info SRC_FILES:)
	$(info $(SRC_FILES))
	$(info CLASS_FILES:)
	$(info $(CLASS_FILES))
