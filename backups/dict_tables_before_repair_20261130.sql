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
INSERT INTO `dict_type` (`id`, `dict_name`, `dict_type`, `status`, `remark`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES (1,'æäº¤è¯­è¨€','SUBMIT_LANGUAGE',1,'åœ¨çº¿åˆ¤é¢˜æ”¯æŒçš„æäº¤è¯­è¨€',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 05:34:12'),(2,'åˆ¤é¢˜ç»“æžœçŠ¶æ€','JUDGE_RESULT_STATUS',1,'æäº¤è®°å½•å’Œåˆ¤é¢˜æœåŠ¡ä½¿ç”¨çš„ç»“æžœçŠ¶æ€',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 05:34:12'),(3,'åˆ¤é¢˜æ¨¡å¼','JUDGE_MODE',1,'é¢˜ç›®è¯„æµ‹æ—¶ä½¿ç”¨çš„åˆ¤é¢˜æ¨¡å¼',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 05:34:12');
/*!40000 ALTER TABLE `dict_type` ENABLE KEYS */;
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
INSERT INTO `dict_data` (`id`, `dict_type`, `dict_label`, `dict_value`, `sort`, `css_class`, `list_class`, `is_default`, `status`, `remark`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES (1,'SUBMIT_LANGUAGE','C++','cpp',1,'blue','primary',1,1,'GNU G++ ç¼–è¯‘è¿è¡Œ',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 05:34:12'),(2,'SUBMIT_LANGUAGE','Java','java',2,'orange','warning',0,1,'Javac ç¼–è¯‘ï¼ŒJava è¿è¡Œ',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 05:34:12'),(3,'SUBMIT_LANGUAGE','Python','python',3,'green','success',0,1,'Python 3 è§£é‡Šæ‰§è¡Œ',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 05:34:12'),(4,'SUBMIT_LANGUAGE','Go','go',4,'cyan','primary',0,1,'Golang ç¼–è¯‘è¿è¡Œ',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 05:34:12'),(5,'SUBMIT_LANGUAGE','JavaScript','javascript',5,'purple','primary',0,1,'Node.js è¿è¡Œ',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 05:34:12'),(6,'JUDGE_RESULT_STATUS','ç­‰å¾…è¯„æµ‹','ç­‰å¾…è¯„æµ‹',1,'default','default',1,1,'æäº¤å·²å…¥é˜Ÿï¼Œç­‰å¾…åˆ¤é¢˜æœºå¤„ç†',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 05:34:12'),(7,'JUDGE_RESULT_STATUS','è¯„æµ‹ä¸­','è¯„æµ‹ä¸­',2,'blue','processing',0,1,'åˆ¤é¢˜æœºæ­£åœ¨è¿è¡Œè¯„æµ‹',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 05:34:12'),(8,'JUDGE_RESULT_STATUS','ç­”æ¡ˆæ­£ç¡®','ç­”æ¡ˆæ­£ç¡®',3,'green','success',0,1,'Accepted',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 05:34:12'),(9,'JUDGE_RESULT_STATUS','ç­”æ¡ˆé”™è¯¯','ç­”æ¡ˆé”™è¯¯',4,'red','danger',0,1,'Wrong Answer',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 05:34:12'),(10,'JUDGE_RESULT_STATUS','ç¼–è¯‘é”™è¯¯','ç¼–è¯‘é”™è¯¯',5,'orange','warning',0,1,'Compile Error',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 05:34:12'),(11,'JUDGE_RESULT_STATUS','è¿è¡Œæ—¶é”™è¯¯','è¿è¡Œæ—¶é”™è¯¯',6,'red','danger',0,1,'Runtime Error',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 05:34:12'),(12,'JUDGE_RESULT_STATUS','æ—¶é—´è¶…å‡ºé™åˆ¶','æ—¶é—´è¶…å‡ºé™åˆ¶',7,'orange','warning',0,1,'Time Limit Exceeded',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 05:34:12'),(13,'JUDGE_RESULT_STATUS','å†…å­˜è¶…å‡ºé™åˆ¶','å†…å­˜è¶…å‡ºé™åˆ¶',8,'orange','warning',0,1,'Memory Limit Exceeded',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 05:34:12'),(14,'JUDGE_RESULT_STATUS','è¾“å‡ºè¶…å‡ºé™åˆ¶','è¾“å‡ºè¶…å‡ºé™åˆ¶',9,'orange','warning',0,1,'Output Limit Exceeded',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 05:34:12'),(15,'JUDGE_RESULT_STATUS','éžæ³•ç³»ç»Ÿè°ƒç”¨','éžæ³•ç³»ç»Ÿè°ƒç”¨',10,'red','danger',0,1,'Dangerous Syscall',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 05:34:12'),(16,'JUDGE_RESULT_STATUS','åˆ¤é¢˜é”™è¯¯','åˆ¤é¢˜é”™è¯¯',11,'red','danger',0,1,'Judge Error',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 05:34:12'),(17,'JUDGE_MODE','æ ‡å‡†åˆ¤é¢˜','standard',1,'blue','primary',1,1,'å¿½ç•¥è¡Œå°¾å’Œæœ«å°¾ç©ºç™½åŽæ¯”è¾ƒè¾“å‡º',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 05:34:12'),(18,'JUDGE_MODE','æµ®ç‚¹åˆ¤é¢˜','float',2,'green','success',0,1,'æŒ‰æµ®ç‚¹è¯¯å·®å®¹å¿åº¦æ¯”è¾ƒè¾“å‡º',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 05:34:12'),(19,'JUDGE_MODE','ç‰¹æ®Šåˆ¤é¢˜','special',3,'purple','primary',0,1,'ä½¿ç”¨é¢˜ç›®æä¾›çš„ C++ checker åˆ¤å®šè¾“å‡º',NULL,'2026-11-30 05:34:12',NULL,'2026-11-30 05:34:12');
/*!40000 ALTER TABLE `dict_data` ENABLE KEYS */;
UNLOCK TABLES;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-11-30  6:11:42
