JC = javac
CLASSPATH = $(DIR_OUT):$(shell printf %s: $(DIR_LIB)/**/*.jar).
JCFLAGS = -d $(DIR_OUT) -sourcepath $(DIR_SRC) -classpath $(CLASSPATH)

DIR_SRC := ./src
DIR_OUT := ./out
DIR_LIB := ./lib

SRC_FILES := $(shell find $(DIR_SRC) -name "*.java")
CLASS_FILES := $(patsubst %.java, $(DIR_OUT)/%.class, $(SRC_FILES:$(DIR_SRC)/%=%))

########################################

.PHONY: all

all: $(CLASS_FILES)
run-zookeeper-impl-test: $(DIR_OUT)/mw/zookeeper/MWZooKeeperImplTest.class
	java -classpath $(CLASSPATH) mw.zookeeper.MWZooKeeperImplTest

run-zookeeper-client: $(DIR_OUT)/mw/zookeeper/MWZooKeeper.class
	java -classpath $(CLASSPATH) mw.zookeeper.MWZooKeeper $(ARGS)

run-zookeeper-server: $(DIR_OUT)/mw/zookeeper/MWZooKeeperServer.class
	java -classpath $(CLASSPATH) mw.zookeeper.MWZooKeeperServer $(ARGS)

run-zookeeper-tree: clean $(DIR_OUT)/mw/zookeeper/MWZooKeeperTreeTester.class
	java -classpath $(CLASSPATH) mw.zookeeper.MWZooKeeperTreeTester $(ARGS)

# run-mapreduce: all $(DIR_OUT)/mw/mapreduce/MWMapReduce.class
# 	java -classpath $(CLASSPATH) mw.mapreduce.MWMapReduce $(ARGS)

# run-dfs-client: $(DIR_OUT)/mw/dfsclient/MWDFSClient.class
#	java -classpath $(CLASSPATH) mw.dfsclient.MWDFSClient $(ARGS)

# run-name-node: $(DIR_OUT)/mw/dfsclient/MWNameNode.class
#	java -classpath $(CLASSPATH) mw.dfsclient.MWNameNode $(ARGS)

# run-data-node:
#	java -classpath $(CLASSPATH):mwdatanode.jar mw.datanode.MWDataNode $(ARGS)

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
