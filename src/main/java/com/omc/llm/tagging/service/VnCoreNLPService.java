package com.omc.llm.tagging.service;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import edu.stanford.nlp.pipeline.StanfordCoreNLP;
import edu.stanford.nlp.pipeline.Annotation;
import edu.stanford.nlp.ling.CoreAnnotations;
import edu.stanford.nlp.ling.CoreLabel;
import edu.stanford.nlp.util.CoreMap;

import jakarta.annotation.PostConstruct;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
public class VnCoreNLPService {

    @Value("${ai.vncorenlp.model-path}")
    private String modelPath;

    private StanfordCoreNLP pipeline;
    private Map<String, Set<String>> vietnameseSynonyms;
    private Set<String> stopWords;

    @PostConstruct
    public void initialize() {
        try {
            log.info("Initializing Vietnamese NLP Service...");

            // Use basic Stanford CoreNLP without Vietnamese-specific models
            Properties props = new Properties();
            props.setProperty("annotators", "tokenize,ssplit,pos");
            // Remove Vietnamese-specific settings that cause errors
            // props.setProperty("tokenize.language", "vi");  // This causes the error
            // Use default English tokenizer for now - can be enhanced later
            
            pipeline = new StanfordCoreNLP(props);

            initializeVietnameseDictionaries();

            log.info("Vietnamese NLP Service initialized successfully");
        } catch (Exception e) {
            log.error("Failed to initialize Vietnamese NLP Service", e);
            throw new RuntimeException("Vietnamese NLP Service initialization failed", e);
        }
    }

    public Set<String> extractBasicTags(String text) {
        if (text == null || text.trim().isEmpty()) {
            return Collections.emptySet();
        }

        Set<String> tags = new HashSet<>();

        try {
            // First extract compound phrases (prioritize these)
            Set<String> compoundPhrases = extractCompoundPhrases(text);
            tags.addAll(compoundPhrases);
            log.debug("Found {} compound phrases: {}", compoundPhrases.size(), compoundPhrases);

            // Create annotation for individual word processing
            Annotation document = new Annotation(text);
            pipeline.annotate(document);

            // Extract tokens with POS and NER  
            List<CoreMap> sentences = document.get(CoreAnnotations.SentencesAnnotation.class);

            for (CoreMap sentence : sentences) {
                for (CoreLabel token : sentence.get(CoreAnnotations.TokensAnnotation.class)) {
                    String word = token.get(CoreAnnotations.TextAnnotation.class).toLowerCase();
                    String pos = token.get(CoreAnnotations.PartOfSpeechAnnotation.class);
                    String ner = token.get(CoreAnnotations.NamedEntityTagAnnotation.class);

                    // Skip if this word is already part of a compound phrase
                    boolean isPartOfCompound = compoundPhrases.stream()
                        .anyMatch(phrase -> phrase.contains(word));
                    
                    if (!isPartOfCompound && isMeaningfulWord(word, pos, ner)) {
                        tags.add(word);

                        // Add synonyms for individual words only
                        if (vietnameseSynonyms.containsKey(word)) {
                            tags.addAll(vietnameseSynonyms.get(word));
                        }
                    }
                }
            }

        } catch (Exception e) {
            log.error("Error processing text with VnCoreNLP: {}", text, e);
        }

        // Filter out stop words and return
        Set<String> filteredTags = tags.stream()
                .filter(tag -> !stopWords.contains(tag))
                .filter(tag -> tag.length() >= 2) // Minimum length filter
                .collect(Collectors.toSet());

        log.debug("Final tags after filtering: {}", filteredTags);
        return filteredTags;
    }

    public List<String> extractNamedEntities(String text) {
        List<String> entities = new ArrayList<>();

        try {
            Annotation document = new Annotation(text);
            pipeline.annotate(document);

            List<CoreMap> sentences = document.get(CoreAnnotations.SentencesAnnotation.class);

            for (CoreMap sentence : sentences) {
                for (CoreLabel token : sentence.get(CoreAnnotations.TokensAnnotation.class)) {
                    String ner = token.get(CoreAnnotations.NamedEntityTagAnnotation.class);
                    if (ner != null && !"O".equals(ner)) {
                        entities.add(token.get(CoreAnnotations.TextAnnotation.class));
                    }
                }
            }
        } catch (Exception e) {
            log.error("Error extracting named entities", e);
        }

        return entities;
    }

    private boolean isMeaningfulWord(String word, String pos, String ner) {
        // Skip if word is too short or contains only digits/special chars
        if (word.length() < 2) {
            return false;
        }
        
        // Skip pure numbers (unless it's a meaningful number like year, model)
        if (word.matches("^\\d+$") && word.length() < 4) {
            return false;
        }
        
        // Always keep named entities
        if (ner != null && !"O".equals(ner)) {
            return true;
        }
        
        // Keep nouns, adjectives, verbs based on POS tags
        if (pos != null && (pos.startsWith("N") || pos.startsWith("A") || pos.startsWith("V"))) {
            return true;
        }
        
        // Keep important brand names and technical terms
        String[] importantTerms = {
            // Brands
            "samsung", "apple", "iphone", "xiaomi", "oppo", "vivo", "huawei", "nokia",
            "nike", "adidas", "puma", "converse", "vans", "reebok", 
            "sony", "lg", "panasonic", "sharp", "toshiba",
            "asus", "acer", "hp", "dell", "lenovo", "msi",
            
            // Technology terms
            "android", "ios", "windows", "macos", "linux",
            "bluetooth", "wifi", "nfc", "usb", "hdmi",
            "oled", "amoled", "lcd", "led", "qled",
            "ram", "rom", "ssd", "hdd", "cpu", "gpu",
            "camera", "selfie", "zoom", "macro", "ultra",
            
            // Vietnamese product terms
            "hàng", "chính", "hãng", "mới", "cũ", "like", "new",
            "bảo", "hành", "miễn", "phí", "ship", "cod",
            "flash", "sale", "giảm", "giá", "khuyến", "mãi",
            
            // Material & Quality
            "cotton", "polyester", "da", "vải", "nhựa", "kim", "loại",
            "cao", "cấp", "premium", "luxury", "basic", "standard",
            "chống", "nước", "chịu", "lực", "bền", "nhẹ",
            
            // Colors
            "đen", "trắng", "xám", "đỏ", "xanh", "vàng", "hồng",
            "nâu", "tím", "cam", "black", "white", "red", "blue",
            "green", "yellow", "pink", "purple", "orange", "grey",
            
            // Sizes
            "nhỏ", "vừa", "lớn", "xl", "xxl", "small", "medium", "large"
        };
        
        String lowerWord = word.toLowerCase();
        for (String term : importantTerms) {
            if (lowerWord.equals(term)) {
                return true;
            }
        }
        
        // Keep words that are long enough and contain letters
        return word.length() >= 3 && word.matches(".*[a-zA-Zàáạảãâầấậẩẫăằắặẳẵèéẹẻẽêềếệểễìíịỉĩòóọỏõôồốộổỗơờớợởỡùúụủũưừứựửữỳýỵỷỹđ].*");
    }

    private Set<String> extractCompoundPhrases(String text) {
        Set<String> phrases = new HashSet<>();
        String lowerText = text.toLowerCase();

        // Vietnamese compound words (từ ghép)
        String[] compoundWords = {
            // Technology
            "điện thoại", "máy tính", "tai nghe", "sạc dự phòng", "màn hình",
            "bàn phím", "chuột máy tính", "ổ cứng", "thẻ nhớ", "camera hành trình",
            
            // Fashion & Accessories  
            "giày thể thao", "áo thun", "quần jean", "váy đầm", "túi xách",
            "đồng hồ", "kính mát", "mũ lưỡi trai", "giày cao gót", "áo khoác",
            "quần short", "áo sơ mi", "đầm công sở", "giày sneaker",
            
            // Home & Living
            "nội thất", "đồ gia dụng", "máy giặt", "tủ lạnh", "điều hòa",
            "bàn ghế", "giường ngủ", "tủ quần áo", "bếp từ", "lò vi sóng",
            "máy hút bụi", "quạt điện", "đèn led", "rèm cửa",
            
            // Beauty & Health
            "mỹ phẩm", "chăm sóc da", "son môi", "kem dưỡng", "nước hoa",
            "sữa rửa mặt", "toner", "serum", "kem chống nắng", "mặt nạ",
            "thuốc bổ", "vitamin", "thực phẩm chức năng",
            
            // Food & Beverage
            "đồ ăn", "thức uống", "bánh kẹo", "mì gói", "nước ngọt",
            "cà phê", "trà sữa", "bánh quy", "chocolate", "snack",
            "đồ khô", "gia vị", "nước mắm", "tương ớt",
            
            // Sports & Outdoor
            "thể thao", "gym fitness", "yoga", "bóng đá", "cầu lông",
            "bơi lội", "chạy bộ", "xe đạp", "đồ thể thao", "giày chạy bộ",
            
            // Books & Media
            "sách văn học", "truyện tranh", "manga", "light novel",
            "sách giáo khoa", "từ điển", "sách kỹ năng",
            
            // Baby & Kids
            "đồ trẻ em", "đồ chơi", "quần áo trẻ em", "sữa bột",
            "tã em bé", "xe đẩy", "ghế ăn dặm", "đồ dùng học tập",
            
            // Brand specific compounds
            "samsung galaxy", "iphone apple", "nike air", "adidas originals",
            "sony playstation", "nintendo switch", "macbook pro", "ipad air",
            "air force", "air max", "ultra boost", "free run"
        };

        // Find compound words in text
        for (String compound : compoundWords) {
            if (lowerText.contains(compound)) {
                phrases.add(compound);
                log.debug("Found compound phrase: {}", compound);
            }
        }

        // Technical specifications patterns
        String[] techPatterns = {
            "\\d+\\s*gb\\b",           // 8GB, 16 GB  
            "\\d+\\s*tb\\b",           // 1TB, 2 TB
            "\\d+\\s*mp\\b",           // 48MP, 200 MP
            "\\d+\\.\\d+\\s*inch\\b",  // 6.1 inch, 6.8 inch
            "\\d+\\s*inch\\b",         // 15 inch, 27 inch
            "\\d+\\s*mah\\b",          // 4000mAh, 5000 mAh
            "\\d+\\s*hz\\b",           // 60Hz, 120 Hz
            "\\d+\\s*w\\b",            // 25W, 65 W
            "\\b\\d{4}\\b",            // Years like 2024, 2023
            "\\bm\\d+\\b",             // M1, M2, M3 chips
            "\\bi\\d+\\b",             // i5, i7, i9 processors
            "\\brtx\\s*\\d+\\b",       // RTX 3060, RTX 4080
            "\\bgtx\\s*\\d+\\b",       // GTX 1660, GTX 1080
            "\\band\\s*\\d+\\b",       // Android 13, Android 14  
            "\\bios\\s*\\d+\\b"        // iOS 17, iOS 16
        };

        for (String pattern : techPatterns) {
            java.util.regex.Pattern p = java.util.regex.Pattern.compile(pattern, java.util.regex.Pattern.CASE_INSENSITIVE);
            java.util.regex.Matcher m = p.matcher(text);
            while (m.find()) {
                String match = m.group().trim().toLowerCase();
                phrases.add(match);
                log.debug("Found tech spec: {}", match);
            }
        }

        // Brand + Model patterns
        String[] brandModelPatterns = {
            "\\b(samsung|iphone|apple|xiaomi|oppo|vivo|huawei|nokia)\\s+[a-z0-9\\s]+\\b",
            "\\b(nike|adidas|puma|converse|vans)\\s+[a-z0-9\\s]+\\b", 
            "\\b(sony|lg|panasonic|sharp|toshiba)\\s+[a-z0-9\\s]+\\b",
            "\\b(asus|acer|hp|dell|lenovo|msi)\\s+[a-z0-9\\s]+\\b"
        };

        for (String pattern : brandModelPatterns) {
            java.util.regex.Pattern p = java.util.regex.Pattern.compile(pattern, java.util.regex.Pattern.CASE_INSENSITIVE);
            java.util.regex.Matcher m = p.matcher(text);
            while (m.find()) {
                String match = m.group().trim().toLowerCase();
                if (match.length() <= 50) { // Avoid too long matches
                    phrases.add(match);
                    log.debug("Found brand+model: {}", match);
                }
            }
        }

        return phrases;
    }

    private void initializeVietnameseDictionaries() {
        // Vietnamese synonyms dictionary
        vietnameseSynonyms = new HashMap<>();

        vietnameseSynonyms.put("sang trọng", Set.of(
                "cao cấp", "đẳng cấp", "luxury", "premium", "tinh tế",
                "lịch lãm", "thanh lịch", "xa hoa", "thượng hạng"
        ));

        vietnameseSynonyms.put("trẻ em", Set.of(
                "thiếu nhi", "em bé", "con nit", "baby", "kid", "children",
                "gia đình", "family-friendly", "kid-friendly"
        ));

        vietnameseSynonyms.put("rộng rãi", Set.of(
                "thoáng mát", "không gian lớn", "spacious", "rộng",
                "thoải mái", "không chật chội"
        ));

        vietnameseSynonyms.put("nhà hàng", Set.of(
                "quán ăn", "restaurant", "dining", "ăn uống", "food service",
                "cuisine", "gastronomy", "bếp"
        ));

        vietnameseSynonyms.put("sạch sẽ", Set.of(
                "vệ sinh", "clean", "hygienic", "gọn gàng", "tinh tươm"
        ));

        // Vietnamese stop words
        stopWords = Set.of(
                "là", "và", "của", "có", "được", "này", "đó", "một", "các",
                "cho", "với", "từ", "trong", "về", "đến", "khi", "mà", "như",
                "để", "sẽ", "bị", "do", "nếu", "theo", "sau", "trước", "giữa"
        );
    }
}
