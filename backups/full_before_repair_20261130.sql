-- MySQL dump 10.13  Distrib 8.0.46, for Linux (x86_64)
--
-- Host: localhost    Database: vnollxonlinejudge
-- ------------------------------------------------------
-- Server version	8.0.46

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

--
-- Table structure for table `comment`
--

DROP TABLE IF EXISTS `comment`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `comment` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `content` text COLLATE utf8mb4_unicode_ci NOT NULL,
  `username` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `create_time` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `problem_id` bigint NOT NULL,
  `parent_id` bigint DEFAULT NULL,
  `user_id` bigint DEFAULT NULL COMMENT 'id',
  PRIMARY KEY (`id`),
  KEY `idx_create_time` (`create_time`),
  KEY `idx_parent_id` (`parent_id`),
  KEY `idx_problem_id` (`problem_id`),
  KEY `idx_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `comment`
--

LOCK TABLES `comment` WRITE;
/*!40000 ALTER TABLE `comment` DISABLE KEYS */;
/*!40000 ALTER TABLE `comment` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `competition`
--

DROP TABLE IF EXISTS `competition`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `competition` (
  `id` int NOT NULL AUTO_INCREMENT,
  `title` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `description` text COLLATE utf8mb4_unicode_ci,
  `begin_time` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL,
  `end_time` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL,
  `password` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `need_password` tinyint(1) DEFAULT NULL,
  `participant_type` varchar(16) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'INDIVIDUAL',
  `number` int DEFAULT '0',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `competition`
--

LOCK TABLES `competition` WRITE;
/*!40000 ALTER TABLE `competition` DISABLE KEYS */;
/*!40000 ALTER TABLE `competition` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `competition_problem`
--

DROP TABLE IF EXISTS `competition_problem`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `competition_problem` (
  `id` int NOT NULL AUTO_INCREMENT,
  `problem_id` bigint NOT NULL,
  `competition_id` int NOT NULL,
  `submit_count` int DEFAULT '0',
  `pass_count` int DEFAULT '0',
  `problem_order` int DEFAULT '0' COMMENT 'æ¯”èµ›å†…é¢˜ç›®é¡ºåº',
  PRIMARY KEY (`id`),
  UNIQUE KEY `problem_id` (`problem_id`,`competition_id`),
  KEY `competition_id` (`competition_id`),
  CONSTRAINT `competition_problem_ibfk_1` FOREIGN KEY (`problem_id`) REFERENCES `problem` (`id`),
  CONSTRAINT `competition_problem_ibfk_2` FOREIGN KEY (`competition_id`) REFERENCES `competition` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `competition_problem`
--

LOCK TABLES `competition_problem` WRITE;
/*!40000 ALTER TABLE `competition_problem` DISABLE KEYS */;
/*!40000 ALTER TABLE `competition_problem` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `competition_team`
--

DROP TABLE IF EXISTS `competition_team`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `competition_team` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `competition_id` int NOT NULL,
  `team_name` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL,
  `leader_name` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  `phone` varchar(30) COLLATE utf8mb4_unicode_ci NOT NULL,
  `email` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL,
  `is_female_team` tinyint(1) NOT NULL DEFAULT '0',
  `school` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `unique_competition_team_name` (`competition_id`,`team_name`),
  UNIQUE KEY `unique_competition_team_email` (`competition_id`,`email`),
  CONSTRAINT `competition_team_ibfk_1` FOREIGN KEY (`competition_id`) REFERENCES `competition` (`id`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `competition_team`
--

LOCK TABLES `competition_team` WRITE;
/*!40000 ALTER TABLE `competition_team` DISABLE KEYS */;
/*!40000 ALTER TABLE `competition_team` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `competition_team_member`
--

DROP TABLE IF EXISTS `competition_team_member`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `competition_team_member` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `competition_id` int NOT NULL,
  `team_id` bigint NOT NULL,
  `real_name` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `competition_team_member_ibfk_1` (`competition_id`),
  KEY `competition_team_member_team_id_index` (`team_id`),
  CONSTRAINT `competition_team_member_ibfk_1` FOREIGN KEY (`competition_id`) REFERENCES `competition` (`id`) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT `competition_team_member_ibfk_2` FOREIGN KEY (`team_id`) REFERENCES `competition_team` (`id`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `competition_team_member`
--

LOCK TABLES `competition_team_member` WRITE;
/*!40000 ALTER TABLE `competition_team_member` DISABLE KEYS */;
/*!40000 ALTER TABLE `competition_team_member` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `competition_user`
--

DROP TABLE IF EXISTS `competition_user`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `competition_user` (
  `competition_id` int NOT NULL,
  `user_id` int NOT NULL,
  `pass_count` bigint NOT NULL DEFAULT '0',
  `penalty_time` int NOT NULL DEFAULT '0',
  `name` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  `is_ended` tinyint(1) NOT NULL DEFAULT '0',
  `ended_at` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  UNIQUE KEY `unique_competition_user` (`competition_id`,`user_id`),
  KEY `user_id` (`user_id`),
  CONSTRAINT `competition_user_ibfk_1` FOREIGN KEY (`competition_id`) REFERENCES `competition` (`id`) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT `competition_user_ibfk_2` FOREIGN KEY (`user_id`) REFERENCES `user` (`id`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `competition_user`
--

LOCK TABLES `competition_user` WRITE;
/*!40000 ALTER TABLE `competition_user` DISABLE KEYS */;
/*!40000 ALTER TABLE `competition_user` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `dict_data`
--

DROP TABLE IF EXISTS `dict_data`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `dict_data` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'å­—å…¸æ•°æ®ä¸»é”®',
  `dict_type` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'å­—å…¸ç±»åž‹ç¼–ç ï¼ˆå…³è” dict_type.dict_typeï¼‰',
  `dict_label` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'å­—å…¸æ ‡ç­¾ï¼ˆå±•ç¤ºæ–‡æœ¬ï¼‰',
  `dict_value` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'å­—å…¸é”®å€¼ï¼ˆä¸šåŠ¡å€¼ï¼‰',
  `sort` int NOT NULL DEFAULT '0' COMMENT 'æŽ’åºï¼Œå‡åº',
  `css_class` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'æ ·å¼å±žæ€§ï¼ˆå¦‚æ ‡ç­¾é¢œè‰² default/primary/success/warning/dangerï¼‰',
  `list_class` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'è¡¨æ ¼å›žæ˜¾æ ·å¼',
  `is_default` tinyint(1) NOT NULL DEFAULT '0' COMMENT 'æ˜¯å¦é»˜è®¤ï¼š1-æ˜¯ 0-å¦',
  `status` tinyint(1) NOT NULL DEFAULT '1' COMMENT 'çŠ¶æ€ï¼š1-æ­£å¸¸ 0-åœç”¨',
  `remark` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'å¤‡æ³¨',
  `create_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'åˆ›å»ºäºº',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'åˆ›å»ºæ—¶é—´',
  `update_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'æ›´æ–°äºº',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'æ›´æ–°æ—¶é—´',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_dict_type_value` (`dict_type`,`dict_value`),
  KEY `idx_dict_data_type` (`dict_type`),
  KEY `idx_dict_data_status` (`status`)
) ENGINE=InnoDB AUTO_INCREMENT=20 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='å­—å…¸æ•°æ®è¡¨';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `dict_data`
--

LOCK TABLES `dict_data` WRITE;
/*!40000 ALTER TABLE `dict_data` DISABLE KEYS */;
INSERT INTO `dict_data` VALUES (1,'SUBMIT_LANGUAGE','C++','cpp',1,'blue','primary',1,1,'GNU G++ 编译运行',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 06:12:08'),(2,'SUBMIT_LANGUAGE','Java','java',2,'orange','warning',0,1,'Javac 编译，Java 运行',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 06:12:08'),(3,'SUBMIT_LANGUAGE','Python','python',3,'green','success',0,1,'Python 3 解释执行',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 06:12:08'),(4,'SUBMIT_LANGUAGE','Go','go',4,'cyan','primary',0,1,'Golang 编译运行',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 06:12:08'),(5,'SUBMIT_LANGUAGE','JavaScript','javascript',5,'purple','primary',0,1,'Node.js 运行',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 06:12:08'),(6,'JUDGE_RESULT_STATUS','等待评测','等待评测',1,'default','default',1,1,'提交已入队，等待判题机处理',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 06:12:08'),(7,'JUDGE_RESULT_STATUS','评测中','评测中',2,'blue','processing',0,1,'判题机正在运行评测',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 06:12:08'),(8,'JUDGE_RESULT_STATUS','答案正确','答案正确',3,'green','success',0,1,'Accepted',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 06:12:08'),(9,'JUDGE_RESULT_STATUS','答案错误','答案错误',4,'red','danger',0,1,'Wrong Answer',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 06:12:08'),(10,'JUDGE_RESULT_STATUS','编译错误','编译错误',5,'orange','warning',0,1,'Compile Error',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 06:12:08'),(11,'JUDGE_RESULT_STATUS','运行时错误','运行时错误',6,'red','danger',0,1,'Runtime Error',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 06:12:08'),(12,'JUDGE_RESULT_STATUS','时间超出限制','时间超出限制',7,'orange','warning',0,1,'Time Limit Exceeded',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 06:12:08'),(13,'JUDGE_RESULT_STATUS','内存超出限制','内存超出限制',8,'orange','warning',0,1,'Memory Limit Exceeded',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 06:12:08'),(14,'JUDGE_RESULT_STATUS','输出超出限制','输出超出限制',9,'orange','warning',0,1,'Output Limit Exceeded',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 06:12:08'),(15,'JUDGE_RESULT_STATUS','非法系统调用','非法系统调用',10,'red','danger',0,1,'Dangerous Syscall',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 06:12:08'),(16,'JUDGE_RESULT_STATUS','判题错误','判题错误',11,'red','danger',0,1,'Judge Error',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 06:12:08'),(17,'JUDGE_MODE','标准判题','standard',1,'blue','primary',1,1,'忽略行尾和末尾空白后比较输出',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 06:12:08'),(18,'JUDGE_MODE','浮点判题','float',2,'green','success',0,1,'按浮点误差容忍度比较输出',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 06:12:08'),(19,'JUDGE_MODE','特殊判题','special',3,'purple','primary',0,1,'使用题目提供的 C++ checker 判定输出',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 06:12:08');
/*!40000 ALTER TABLE `dict_data` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `dict_type`
--

DROP TABLE IF EXISTS `dict_type`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `dict_type` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'å­—å…¸ä¸»é”®',
  `dict_name` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'å­—å…¸åç§°',
  `dict_type` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'å­—å…¸ç±»åž‹ç¼–ç ï¼ˆè‹±æ–‡ï¼Œå”¯ä¸€ï¼‰',
  `status` tinyint(1) NOT NULL DEFAULT '1' COMMENT 'çŠ¶æ€ï¼š1-æ­£å¸¸ 0-åœç”¨',
  `remark` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'å¤‡æ³¨',
  `create_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'åˆ›å»ºäºº',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'åˆ›å»ºæ—¶é—´',
  `update_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'æ›´æ–°äºº',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'æ›´æ–°æ—¶é—´',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_dict_type` (`dict_type`)
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='å­—å…¸ç±»åž‹è¡¨';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `dict_type`
--

LOCK TABLES `dict_type` WRITE;
/*!40000 ALTER TABLE `dict_type` DISABLE KEYS */;
INSERT INTO `dict_type` VALUES (1,'提交语言','SUBMIT_LANGUAGE',1,'在线判题支持的提交语言',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 06:12:08'),(2,'判题结果状态','JUDGE_RESULT_STATUS',1,'提交记录和判题服务使用的结果状态',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 06:12:08'),(3,'判题模式','JUDGE_MODE',1,'题目评测时使用的判题模式',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 06:12:08');
/*!40000 ALTER TABLE `dict_type` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `notification`
--

DROP TABLE IF EXISTS `notification`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `notification` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `title` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `description` text COLLATE utf8mb4_unicode_ci,
  `create_time` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `user_id` bigint NOT NULL,
  `is_read` tinyint(1) DEFAULT '0',
  `comment_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_create_time` (`create_time`),
  KEY `notification_user_id_is_read_index` (`user_id`,`is_read`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `notification`
--

LOCK TABLES `notification` WRITE;
/*!40000 ALTER TABLE `notification` DISABLE KEYS */;
/*!40000 ALTER TABLE `notification` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `permission`
--

DROP TABLE IF EXISTS `permission`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `permission` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'æƒé™ID',
  `code` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'æƒé™ç ',
  `name` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'æƒé™åç§°',
  `description` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'æƒé™æè¿°',
  `module` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'æ‰€å±žæ¨¡å—',
  `status` tinyint DEFAULT '1' COMMENT 'çŠ¶æ€ï¼š1-å¯ç”¨ï¼Œ0-ç¦ç”¨',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT 'åˆ›å»ºæ—¶é—´',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'æ›´æ–°æ—¶é—´',
  PRIMARY KEY (`id`),
  UNIQUE KEY `code` (`code`),
  KEY `idx_code` (`code`),
  KEY `idx_module` (`module`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB AUTO_INCREMENT=53 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='æƒé™è¡¨';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `permission`
--

LOCK TABLES `permission` WRITE;
/*!40000 ALTER TABLE `permission` DISABLE KEYS */;
INSERT INTO `permission` VALUES (1,'user:view','æŸ¥çœ‹ç”¨æˆ·','æŸ¥çœ‹ç”¨æˆ·åˆ—è¡¨å’Œè¯¦æƒ…','user',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(2,'user:create','åˆ›å»ºç”¨æˆ·','åˆ›å»ºæ–°ç”¨æˆ·','user',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(3,'user:update','æ›´æ–°ç”¨æˆ·','æ›´æ–°ç”¨æˆ·ä¿¡æ¯','user',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(4,'user:delete','åˆ é™¤ç”¨æˆ·','åˆ é™¤ç”¨æˆ·','user',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(5,'user:manage','ç®¡ç†ç”¨æˆ·','ç”¨æˆ·ç®¡ç†çš„å®Œæ•´æƒé™','user',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(6,'problem:view','æŸ¥çœ‹é¢˜ç›®','æŸ¥çœ‹é¢˜ç›®åˆ—è¡¨å’Œè¯¦æƒ…','problem',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(7,'problem:create','åˆ›å»ºé¢˜ç›®','åˆ›å»ºæ–°é¢˜ç›®','problem',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(8,'problem:update','æ›´æ–°é¢˜ç›®','æ›´æ–°é¢˜ç›®ä¿¡æ¯','problem',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(9,'problem:delete','åˆ é™¤é¢˜ç›®','åˆ é™¤é¢˜ç›®','problem',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(10,'problem:manage','ç®¡ç†é¢˜ç›®','é¢˜ç›®ç®¡ç†çš„å®Œæ•´æƒé™','problem',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(11,'competition:view','æŸ¥çœ‹æ¯”èµ›','æŸ¥çœ‹æ¯”èµ›åˆ—è¡¨å’Œè¯¦æƒ…','competition',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(12,'competition:create','åˆ›å»ºæ¯”èµ›','åˆ›å»ºæ–°æ¯”èµ›','competition',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(13,'competition:update','æ›´æ–°æ¯”èµ›','æ›´æ–°æ¯”èµ›ä¿¡æ¯','competition',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(14,'competition:delete','åˆ é™¤æ¯”èµ›','åˆ é™¤æ¯”èµ›','competition',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(15,'competition:manage','ç®¡ç†æ¯”èµ›','æ¯”èµ›ç®¡ç†çš„å®Œæ•´æƒé™','competition',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(18,'practice:view','æŸ¥çœ‹ç»ƒä¹ ','æŸ¥çœ‹ç»ƒä¹ åˆ—è¡¨å’Œè¯¦æƒ…','practice',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(19,'practice:create','åˆ›å»ºç»ƒä¹ ','åˆ›å»ºæ–°ç»ƒä¹ ','practice',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(20,'practice:update','æ›´æ–°ç»ƒä¹ ','æ›´æ–°ç»ƒä¹ ä¿¡æ¯','practice',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(21,'practice:delete','åˆ é™¤ç»ƒä¹ ','åˆ é™¤ç»ƒä¹ ','practice',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(22,'practice:manage','ç®¡ç†ç»ƒä¹ ','ç»ƒä¹ ç®¡ç†çš„å®Œæ•´æƒé™','practice',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(23,'submission:view','æŸ¥çœ‹æäº¤','æŸ¥çœ‹è‡ªå·±çš„æäº¤è®°å½•','submission',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(24,'submission:view_all','æŸ¥çœ‹æ‰€æœ‰æäº¤','æŸ¥çœ‹æ‰€æœ‰ç”¨æˆ·çš„æäº¤è®°å½•','submission',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(25,'submission:rejudge','é‡æ–°è¯„æµ‹','é‡æ–°è¯„æµ‹æäº¤','submission',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(26,'submission:submit','æäº¤ä»£ç ','æäº¤ä»£ç è¿›è¡Œè¯„æµ‹','submission',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(27,'solve:view','æŸ¥çœ‹é¢˜è§£','æŸ¥çœ‹é¢˜è§£','solve',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(28,'solve:create','åˆ›å»ºé¢˜è§£','åˆ›å»ºæ–°é¢˜è§£','solve',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(29,'solve:update','æ›´æ–°é¢˜è§£','æ›´æ–°é¢˜è§£','solve',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(30,'solve:delete','åˆ é™¤é¢˜è§£','åˆ é™¤é¢˜è§£','solve',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(31,'solve:audit','å®¡æ ¸é¢˜è§£','å®¡æ ¸é¢˜è§£','solve',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(32,'tag:view','æŸ¥çœ‹æ ‡ç­¾','æŸ¥çœ‹æ ‡ç­¾åˆ—è¡¨','tag',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(33,'tag:create','åˆ›å»ºæ ‡ç­¾','åˆ›å»ºæ–°æ ‡ç­¾','tag',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(34,'tag:update','æ›´æ–°æ ‡ç­¾','æ›´æ–°æ ‡ç­¾','tag',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(35,'tag:delete','åˆ é™¤æ ‡ç­¾','åˆ é™¤æ ‡ç­¾','tag',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(36,'notification:view','æŸ¥çœ‹é€šçŸ¥','æŸ¥çœ‹é€šçŸ¥','notification',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(37,'notification:create','åˆ›å»ºé€šçŸ¥','åˆ›å»ºç³»ç»Ÿé€šçŸ¥','notification',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(38,'notification:delete','åˆ é™¤é€šçŸ¥','åˆ é™¤é€šçŸ¥','notification',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(40,'comment:create','å‘å¸ƒè¯„è®º','å‘å¸ƒè¯„è®º','social',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(41,'comment:delete','åˆ é™¤è¯„è®º','åˆ é™¤è¯„è®º','social',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(45,'system:settings','ç³»ç»Ÿè®¾ç½®','ä¿®æ”¹ç³»ç»Ÿè®¾ç½®','system',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(46,'system:monitor','ç³»ç»Ÿç›‘æŽ§','æŸ¥çœ‹ç³»ç»Ÿç›‘æŽ§ä¿¡æ¯','system',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(47,'system:log','ç³»ç»Ÿæ—¥å¿—','æŸ¥çœ‹ç³»ç»Ÿæ—¥å¿—','system',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(48,'role:view','æŸ¥çœ‹è§’è‰²','æŸ¥çœ‹è§’è‰²åˆ—è¡¨','role',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(49,'role:create','åˆ›å»ºè§’è‰²','åˆ›å»ºæ–°è§’è‰²','role',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(50,'role:update','æ›´æ–°è§’è‰²','æ›´æ–°è§’è‰²ä¿¡æ¯','role',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(51,'role:delete','åˆ é™¤è§’è‰²','åˆ é™¤è§’è‰²','role',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(52,'permission:assign','åˆ†é…æƒé™','ä¸ºè§’è‰²åˆ†é…æƒé™','role',1,'2026-11-30 05:34:13','2026-11-30 05:34:13');
/*!40000 ALTER TABLE `permission` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `practice`
--

DROP TABLE IF EXISTS `practice`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `practice` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'ç»ƒä¹ ID',
  `title` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'ç»ƒä¹ æ ‡é¢˜',
  `description` text COLLATE utf8mb4_unicode_ci COMMENT 'ç»ƒä¹ æè¿°',
  `create_time` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'åˆ›å»ºæ—¶é—´',
  `is_public` tinyint(1) DEFAULT '1' COMMENT 'æ˜¯å¦å…¬å¼€ 1-å…¬å¼€ 0-ç§æœ‰',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='ç»ƒä¹ è¡¨';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `practice`
--

LOCK TABLES `practice` WRITE;
/*!40000 ALTER TABLE `practice` DISABLE KEYS */;
/*!40000 ALTER TABLE `practice` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `practice_problem`
--

DROP TABLE IF EXISTS `practice_problem`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `practice_problem` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'å…³è”ID',
  `practice_id` bigint NOT NULL COMMENT 'ç»ƒä¹ ID',
  `problem_id` bigint NOT NULL COMMENT 'é¢˜ç›®ID',
  `problem_order` int DEFAULT '0' COMMENT 'é¢˜ç›®é¡ºåº',
  PRIMARY KEY (`id`),
  KEY `idx_practice_id` (`practice_id`),
  KEY `idx_problem_id` (`problem_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='ç»ƒä¹ é¢˜ç›®å…³è”è¡¨';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `practice_problem`
--

LOCK TABLES `practice_problem` WRITE;
/*!40000 ALTER TABLE `practice_problem` DISABLE KEYS */;
/*!40000 ALTER TABLE `practice_problem` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `problem`
--

DROP TABLE IF EXISTS `problem`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `problem` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `title` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `description` text COLLATE utf8mb4_unicode_ci,
  `time_limit` int DEFAULT NULL,
  `memory_limit` int DEFAULT NULL,
  `difficulty` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `input_example` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `output_example` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `datazip` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `judge_mode` varchar(20) COLLATE utf8mb4_unicode_ci DEFAULT 'standard',
  `checker_file` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `hint` text COLLATE utf8mb4_unicode_ci,
  `input_format` text COLLATE utf8mb4_unicode_ci,
  `output_format` text COLLATE utf8mb4_unicode_ci,
  `submit_count` int DEFAULT '0',
  `pass_count` int DEFAULT '0',
  `open` tinyint(1) DEFAULT '0',
  `version` int DEFAULT '1',
  `snake_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_problem_id` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `problem`
--

LOCK TABLES `problem` WRITE;
/*!40000 ALTER TABLE `problem` DISABLE KEYS */;
/*!40000 ALTER TABLE `problem` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `problem_example`
--

DROP TABLE IF EXISTS `problem_example`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `problem_example` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'æ ·ä¾‹ID',
  `problem_id` bigint NOT NULL COMMENT 'é¢˜ç›®ID',
  `input` text COLLATE utf8mb4_unicode_ci COMMENT 'è¾“å…¥æ ·ä¾‹',
  `output` text COLLATE utf8mb4_unicode_ci COMMENT 'è¾“å‡ºæ ·ä¾‹',
  `sort_order` int DEFAULT '0' COMMENT 'æŽ’åºåºå·',
  `is_public` tinyint(1) DEFAULT '1' COMMENT 'æ˜¯å¦å…¬å¼€',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT 'åˆ›å»ºæ—¶é—´',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'æ›´æ–°æ—¶é—´',
  PRIMARY KEY (`id`),
  KEY `problem_example_fk` (`problem_id`),
  CONSTRAINT `problem_example_fk` FOREIGN KEY (`problem_id`) REFERENCES `problem` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='é¢˜ç›®æ ·ä¾‹è¡¨';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `problem_example`
--

LOCK TABLES `problem_example` WRITE;
/*!40000 ALTER TABLE `problem_example` DISABLE KEYS */;
/*!40000 ALTER TABLE `problem_example` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `problem_tag`
--

DROP TABLE IF EXISTS `problem_tag`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `problem_tag` (
  `problem_id` bigint NOT NULL,
  `create_time` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `tag_name` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  UNIQUE KEY `idx_problem_tag` (`problem_id`,`tag_name`),
  KEY `fk_problem_tags_tag_name` (`tag_name`),
  KEY `idx_problem_id` (`problem_id`),
  CONSTRAINT `fk_problem_tags_tag_name` FOREIGN KEY (`tag_name`) REFERENCES `tag` (`name`),
  CONSTRAINT `problem_tag_ibfk_1` FOREIGN KEY (`problem_id`) REFERENCES `problem` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `problem_tag`
--

LOCK TABLES `problem_tag` WRITE;
/*!40000 ALTER TABLE `problem_tag` DISABLE KEYS */;
/*!40000 ALTER TABLE `problem_tag` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `role`
--

DROP TABLE IF EXISTS `role`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `role` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'è§’è‰²ID',
  `code` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'è§’è‰²ç ',
  `name` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'è§’è‰²åç§°',
  `description` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'è§’è‰²æè¿°',
  `status` tinyint DEFAULT '1' COMMENT 'çŠ¶æ€ï¼š1-å¯ç”¨ï¼Œ0-ç¦ç”¨',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT 'åˆ›å»ºæ—¶é—´',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'æ›´æ–°æ—¶é—´',
  PRIMARY KEY (`id`),
  UNIQUE KEY `code` (`code`),
  KEY `idx_code` (`code`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='è§’è‰²è¡¨';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `role`
--

LOCK TABLES `role` WRITE;
/*!40000 ALTER TABLE `role` DISABLE KEYS */;
INSERT INTO `role` VALUES (1,'SUPER_ADMIN','è¶…çº§ç®¡ç†å‘˜','æ‹¥æœ‰ç³»ç»Ÿæ‰€æœ‰æƒé™',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(2,'ADMIN','ç®¡ç†å‘˜','æ‹¥æœ‰å¤§éƒ¨åˆ†ç®¡ç†æƒé™',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(3,'USER','æ™®é€šç”¨æˆ·','æ‹¥æœ‰åŸºæœ¬ä½¿ç”¨æƒé™',1,'2026-11-30 05:34:13','2026-11-30 05:34:13'),(4,'TEACHER','æ•™å¸ˆ','æ•™å¸ˆè§’è‰²ï¼Œå¯ç®¡ç†é¢˜ç›®/æ¯”èµ›/ç»ƒä¹ ã€æŸ¥çœ‹å­¦ç”Ÿæäº¤ä¸Žæ•°æ®ç»Ÿè®¡',1,'2026-11-30 05:34:13','2026-11-30 05:34:13');
/*!40000 ALTER TABLE `role` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `role_permission`
--

DROP TABLE IF EXISTS `role_permission`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `role_permission` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'ä¸»é”®ID',
  `role_id` bigint NOT NULL COMMENT 'è§’è‰²ID',
  `permission_id` bigint NOT NULL COMMENT 'æƒé™ID',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT 'åˆ›å»ºæ—¶é—´',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_role_permission` (`role_id`,`permission_id`),
  KEY `idx_permission_id` (`permission_id`),
  KEY `idx_role_id` (`role_id`)
) ENGINE=InnoDB AUTO_INCREMENT=172 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='è§’è‰²-æƒé™å…³è”è¡¨';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `role_permission`
--

LOCK TABLES `role_permission` WRITE;
/*!40000 ALTER TABLE `role_permission` DISABLE KEYS */;
INSERT INTO `role_permission` VALUES (1,1,1,'2026-11-30 05:34:13'),(2,1,2,'2026-11-30 05:34:13'),(3,1,3,'2026-11-30 05:34:13'),(4,1,4,'2026-11-30 05:34:13'),(5,1,5,'2026-11-30 05:34:13'),(6,1,6,'2026-11-30 05:34:13'),(7,1,7,'2026-11-30 05:34:13'),(8,1,8,'2026-11-30 05:34:13'),(9,1,9,'2026-11-30 05:34:13'),(10,1,10,'2026-11-30 05:34:13'),(11,1,11,'2026-11-30 05:34:13'),(12,1,12,'2026-11-30 05:34:13'),(13,1,13,'2026-11-30 05:34:13'),(14,1,14,'2026-11-30 05:34:13'),(15,1,15,'2026-11-30 05:34:13'),(16,1,18,'2026-11-30 05:34:13'),(17,1,19,'2026-11-30 05:34:13'),(18,1,20,'2026-11-30 05:34:13'),(19,1,21,'2026-11-30 05:34:13'),(20,1,22,'2026-11-30 05:34:13'),(21,1,23,'2026-11-30 05:34:13'),(22,1,24,'2026-11-30 05:34:13'),(23,1,25,'2026-11-30 05:34:13'),(24,1,26,'2026-11-30 05:34:13'),(25,1,27,'2026-11-30 05:34:13'),(26,1,28,'2026-11-30 05:34:13'),(27,1,29,'2026-11-30 05:34:13'),(28,1,30,'2026-11-30 05:34:13'),(29,1,31,'2026-11-30 05:34:13'),(30,1,32,'2026-11-30 05:34:13'),(31,1,33,'2026-11-30 05:34:13'),(32,1,34,'2026-11-30 05:34:13'),(33,1,35,'2026-11-30 05:34:13'),(34,1,36,'2026-11-30 05:34:13'),(35,1,37,'2026-11-30 05:34:13'),(36,1,38,'2026-11-30 05:34:13'),(37,1,40,'2026-11-30 05:34:13'),(38,1,41,'2026-11-30 05:34:13'),(39,1,45,'2026-11-30 05:34:13'),(40,1,46,'2026-11-30 05:34:13'),(41,1,47,'2026-11-30 05:34:13'),(42,1,48,'2026-11-30 05:34:13'),(43,1,49,'2026-11-30 05:34:13'),(44,1,50,'2026-11-30 05:34:13'),(45,1,51,'2026-11-30 05:34:13'),(46,1,52,'2026-11-30 05:34:13'),(64,2,1,'2026-11-30 05:34:13'),(65,2,2,'2026-11-30 05:34:13'),(66,2,3,'2026-11-30 05:34:13'),(67,2,4,'2026-11-30 05:34:13'),(68,2,5,'2026-11-30 05:34:13'),(69,2,6,'2026-11-30 05:34:13'),(70,2,7,'2026-11-30 05:34:13'),(71,2,8,'2026-11-30 05:34:13'),(72,2,9,'2026-11-30 05:34:13'),(73,2,10,'2026-11-30 05:34:13'),(74,2,11,'2026-11-30 05:34:13'),(75,2,12,'2026-11-30 05:34:13'),(76,2,13,'2026-11-30 05:34:13'),(77,2,14,'2026-11-30 05:34:13'),(78,2,15,'2026-11-30 05:34:13'),(79,2,18,'2026-11-30 05:34:13'),(80,2,19,'2026-11-30 05:34:13'),(81,2,20,'2026-11-30 05:34:13'),(82,2,21,'2026-11-30 05:34:13'),(83,2,22,'2026-11-30 05:34:13'),(84,2,23,'2026-11-30 05:34:13'),(85,2,24,'2026-11-30 05:34:13'),(86,2,25,'2026-11-30 05:34:13'),(87,2,26,'2026-11-30 05:34:13'),(88,2,27,'2026-11-30 05:34:13'),(89,2,28,'2026-11-30 05:34:13'),(90,2,29,'2026-11-30 05:34:13'),(91,2,30,'2026-11-30 05:34:13'),(92,2,31,'2026-11-30 05:34:13'),(93,2,32,'2026-11-30 05:34:13'),(94,2,33,'2026-11-30 05:34:13'),(95,2,34,'2026-11-30 05:34:13'),(96,2,35,'2026-11-30 05:34:13'),(97,2,36,'2026-11-30 05:34:13'),(98,2,37,'2026-11-30 05:34:13'),(99,2,38,'2026-11-30 05:34:13'),(100,2,40,'2026-11-30 05:34:13'),(101,2,41,'2026-11-30 05:34:13'),(127,3,6,'2026-11-30 05:34:13'),(128,3,11,'2026-11-30 05:34:13'),(129,3,18,'2026-11-30 05:34:13'),(130,3,23,'2026-11-30 05:34:13'),(131,3,26,'2026-11-30 05:34:13'),(132,3,27,'2026-11-30 05:34:13'),(133,3,28,'2026-11-30 05:34:13'),(134,3,32,'2026-11-30 05:34:13'),(135,3,36,'2026-11-30 05:34:13'),(136,3,40,'2026-11-30 05:34:13'),(137,3,41,'2026-11-30 05:34:13'),(138,4,6,'2026-11-30 05:34:13'),(139,4,7,'2026-11-30 05:34:13'),(140,4,8,'2026-11-30 05:34:13'),(141,4,9,'2026-11-30 05:34:13'),(142,4,10,'2026-11-30 05:34:13'),(143,4,11,'2026-11-30 05:34:13'),(144,4,12,'2026-11-30 05:34:13'),(145,4,13,'2026-11-30 05:34:13'),(146,4,14,'2026-11-30 05:34:13'),(147,4,15,'2026-11-30 05:34:13'),(148,4,18,'2026-11-30 05:34:13'),(149,4,19,'2026-11-30 05:34:13'),(150,4,20,'2026-11-30 05:34:13'),(151,4,21,'2026-11-30 05:34:13'),(152,4,22,'2026-11-30 05:34:13'),(153,4,23,'2026-11-30 05:34:13'),(154,4,24,'2026-11-30 05:34:13'),(155,4,25,'2026-11-30 05:34:13'),(156,4,26,'2026-11-30 05:34:13'),(157,4,27,'2026-11-30 05:34:13'),(158,4,28,'2026-11-30 05:34:13'),(159,4,29,'2026-11-30 05:34:13'),(160,4,30,'2026-11-30 05:34:13'),(161,4,31,'2026-11-30 05:34:13'),(162,4,32,'2026-11-30 05:34:13'),(163,4,33,'2026-11-30 05:34:13'),(164,4,34,'2026-11-30 05:34:13'),(165,4,35,'2026-11-30 05:34:13'),(166,4,36,'2026-11-30 05:34:13'),(167,4,37,'2026-11-30 05:34:13'),(168,4,38,'2026-11-30 05:34:13'),(169,4,40,'2026-11-30 05:34:13'),(170,4,41,'2026-11-30 05:34:13'),(171,4,46,'2026-11-30 05:34:13');
/*!40000 ALTER TABLE `role_permission` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `solve`
--

DROP TABLE IF EXISTS `solve`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `solve` (
  `id` int NOT NULL AUTO_INCREMENT,
  `content` text COLLATE utf8mb4_unicode_ci,
  `user_id` bigint DEFAULT NULL,
  `problem_id` bigint DEFAULT NULL,
  `create_time` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `name` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `problem_name` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `title` text COLLATE utf8mb4_unicode_ci NOT NULL,
  `status` int DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `solve`
--

LOCK TABLES `solve` WRITE;
/*!40000 ALTER TABLE `solve` DISABLE KEYS */;
/*!40000 ALTER TABLE `solve` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `submission`
--

DROP TABLE IF EXISTS `submission`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `submission` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'ID',
  `user_name` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `status` text COLLATE utf8mb4_unicode_ci COMMENT 'Pending, Accepted, WrongAnswer',
  `create_time` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'YYYY-MM-DD HH:mm:ss',
  `language` varchar(20) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'C++, Java, Python',
  `problem_id` bigint DEFAULT NULL COMMENT 'ID',
  `time` int DEFAULT NULL,
  `user_id` bigint DEFAULT NULL,
  `problem_name` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `code` text COLLATE utf8mb4_unicode_ci,
  `competition_id` bigint DEFAULT '0',
  `team_id` bigint DEFAULT NULL,
  `memory` int NOT NULL,
  `snowflake_id` bigint DEFAULT NULL,
  `error_info` text COLLATE utf8mb4_unicode_ci,
  `pass_count` int DEFAULT NULL COMMENT 'é€šè¿‡çš„æ•°æ®ç»„æ•°',
  `test_count` int DEFAULT NULL COMMENT 'æ€»æ•°æ®ç»„æ•°',
  `queue_ahead` int DEFAULT NULL COMMENT 'å…¥åº“æ—¶è®°å½•çš„å‰æ–¹æŽ’é˜Ÿæ•°å¿«ç…§',
  PRIMARY KEY (`id`),
  KEY `submission_snowflake_id_index` (`snowflake_id`),
  KEY `submission_team_id_index` (`team_id`),
  KEY `submission_status_snowflake_id_index` (`status`(20),`snowflake_id`),
  KEY `submission_competition_id_problem_id_status_index` (`competition_id`,`problem_id`,`status`(20)),
  KEY `submission_competition_id_user_id_index` (`competition_id`,`user_id`),
  KEY `submission_competition_id_team_id_index` (`competition_id`,`team_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `submission`
--

LOCK TABLES `submission` WRITE;
/*!40000 ALTER TABLE `submission` DISABLE KEYS */;
/*!40000 ALTER TABLE `submission` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `tag`
--

DROP TABLE IF EXISTS `tag`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `tag` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `name` (`name`)
) ENGINE=InnoDB AUTO_INCREMENT=31 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `tag`
--

LOCK TABLES `tag` WRITE;
/*!40000 ALTER TABLE `tag` DISABLE KEYS */;
INSERT INTO `tag` VALUES (15,'å †ï¼ˆä¼˜å…ˆé˜Ÿåˆ—ï¼‰'),(27,'å­—å…¸æ ‘'),(2,'å­—ç¬¦ä¸²'),(14,'å›¾'),(17,'å›žæº¯'),(3,'å“ˆå¸Œè¡¨'),(25,'å‰ç¼€å’Œ'),(29,'å•è°ƒæ ˆ'),(30,'å•è°ƒé˜Ÿåˆ—'),(21,'åˆ†æ²»'),(10,'å¹¿åº¦ä¼˜å…ˆæœç´¢'),(26,'å¹¶æŸ¥é›†'),(22,'ä½è¿ç®—'),(23,'åŒæŒ‡é’ˆ'),(12,'äºŒå‰æ ‘'),(9,'äºŒåˆ†æŸ¥æ‰¾'),(4,'åŠ¨æ€è§„åˆ’'),(11,'æ ‘'),(18,'æ ˆ'),(16,'æ¨¡æ‹Ÿ'),(8,'æ·±åº¦ä¼˜å…ˆæœç´¢'),(24,'æ»‘åŠ¨çª—å£'),(5,'æ•°å­¦'),(1,'æ•°ç»„'),(6,'æŽ’åº'),(28,'çº¿æ®µæ ‘'),(7,'è´ªå¿ƒ'),(19,'é˜Ÿåˆ—'),(13,'é“¾è¡¨'),(20,'é€’å½’');
/*!40000 ALTER TABLE `tag` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `user`
--

DROP TABLE IF EXISTS `user`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `user` (
  `id` int NOT NULL AUTO_INCREMENT,
  `name` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `password` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT '123456',
  `email` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `submit_count` int DEFAULT '0',
  `pass_count` int DEFAULT '0',
  `penalty_time` int DEFAULT '0',
  `version` int DEFAULT '1',
  `identity` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'USER',
  `salt` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `avatar` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `signature` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `last_login_time` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `email` (`email`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `user`
--

LOCK TABLES `user` WRITE;
/*!40000 ALTER TABLE `user` DISABLE KEYS */;
INSERT INTO `user` VALUES (1,'admin','$2a$10$1pcncIUs/.k3MTLeRx2V3.L56j9/1lMqtHOv5a3QyLT7GMeKh97V6','admin@vnollx.local',0,0,0,1,'SUPER_ADMIN','$2a$10$1pcncIUs/.k3MTLeRx2V3.',NULL,NULL,'2026-11-30 13:54:31');
/*!40000 ALTER TABLE `user` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `user_role`
--

DROP TABLE IF EXISTS `user_role`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `user_role` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'ä¸»é”®ID',
  `user_id` bigint NOT NULL COMMENT 'ç”¨æˆ·ID',
  `role_id` bigint NOT NULL COMMENT 'è§’è‰²ID',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT 'åˆ›å»ºæ—¶é—´',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_role` (`user_id`,`role_id`),
  KEY `idx_role_id` (`role_id`),
  KEY `idx_user_id` (`user_id`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='ç”¨æˆ·-è§’è‰²å…³è”è¡¨';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `user_role`
--

LOCK TABLES `user_role` WRITE;
/*!40000 ALTER TABLE `user_role` DISABLE KEYS */;
INSERT INTO `user_role` VALUES (1,1,1,'2026-11-30 05:54:10');
/*!40000 ALTER TABLE `user_role` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `user_solved_problem`
--

DROP TABLE IF EXISTS `user_solved_problem`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `user_solved_problem` (
  `user_id` int NOT NULL,
  `problem_id` bigint NOT NULL,
  `competition_id` int NOT NULL,
  `problem_name` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`user_id`,`problem_id`,`competition_id`),
  KEY `problem_id` (`problem_id`),
  KEY `user_solved_problem_user_id_index` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `user_solved_problem`
--

LOCK TABLES `user_solved_problem` WRITE;
/*!40000 ALTER TABLE `user_solved_problem` DISABLE KEYS */;
/*!40000 ALTER TABLE `user_solved_problem` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `user_tag`
--

DROP TABLE IF EXISTS `user_tag`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `user_tag` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `pass_count` bigint DEFAULT '0',
  `user_id` bigint DEFAULT NULL,
  `tag` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `submit_count` bigint DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `user_tag_pk` (`user_id`,`tag`),
  KEY `user_tag_user_id_index` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `user_tag`
--

LOCK TABLES `user_tag` WRITE;
/*!40000 ALTER TABLE `user_tag` DISABLE KEYS */;
/*!40000 ALTER TABLE `user_tag` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Dumping routines for database 'vnollxonlinejudge'
--
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-11-30  6:13:37
