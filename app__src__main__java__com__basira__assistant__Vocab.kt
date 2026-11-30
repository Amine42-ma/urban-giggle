package com.basira.assistant

import android.content.Context

/** Arabic and French names for the (English) labels that the on-device image model returns. */
object Vocab {
    // English label (lowercase) -> (Arabic, French)
    private val words: Map<String, Pair<String, String>> = mapOf(
        // people
        "person" to ("شخص" to "personne"),
        "people" to ("أشخاص" to "des personnes"),
        "crowd" to ("حشد" to "foule"),
        "face" to ("وجه" to "visage"),
        "hand" to ("يد" to "main"),
        "child" to ("طفل" to "enfant"),
        // vehicles
        "car" to ("سيارة" to "voiture"),
        "vehicle" to ("مركبة" to "véhicule"),
        "motor vehicle" to ("مركبة" to "véhicule à moteur"),
        "land vehicle" to ("مركبة" to "véhicule"),
        "bus" to ("حافلة" to "bus"),
        "truck" to ("شاحنة" to "camion"),
        "van" to ("شاحنة صغيرة" to "camionnette"),
        "taxi" to ("سيارة أجرة" to "taxi"),
        "motorcycle" to ("دراجة نارية" to "moto"),
        "bicycle" to ("دراجة هوائية" to "vélo"),
        "train" to ("قطار" to "train"),
        "airplane" to ("طائرة" to "avion"),
        "boat" to ("قارب" to "bateau"),
        "wheel" to ("عجلة" to "roue"),
        "tire" to ("إطار" to "pneu"),
        // buildings and places
        "building" to ("مبنى" to "bâtiment"),
        "skyscraper" to ("ناطحة سحاب" to "gratte-ciel"),
        "house" to ("منزل" to "maison"),
        "door" to ("باب" to "porte"),
        "window" to ("نافذة" to "fenêtre"),
        "wall" to ("جدار" to "mur"),
        "floor" to ("أرضية" to "sol"),
        "ceiling" to ("سقف" to "plafond"),
        "stairs" to ("درج" to "escalier"),
        "fence" to ("سياج" to "clôture"),
        "gate" to ("بوابة" to "portail"),
        "bridge" to ("جسر" to "pont"),
        "tower" to ("برج" to "tour"),
        "roof" to ("سطح" to "toit"),
        "room" to ("غرفة" to "pièce"),
        "kitchen" to ("مطبخ" to "cuisine"),
        "bathroom" to ("حمام" to "salle de bain"),
        "city" to ("مدينة" to "ville"),
        "street" to ("شارع" to "rue"),
        "road" to ("طريق" to "route"),
        "road surface" to ("سطح الطريق" to "chaussée"),
        "asphalt" to ("إسفلت" to "asphalte"),
        "sidewalk" to ("رصيف" to "trottoir"),
        "traffic light" to ("إشارة مرور" to "feu de circulation"),
        "street light" to ("عمود إنارة" to "lampadaire"),
        "signage" to ("لافتة" to "panneau"),
        "street sign" to ("لافتة طريق" to "panneau de rue"),
        // nature
        "tree" to ("شجرة" to "arbre"),
        "plant" to ("نبات" to "plante"),
        "flower" to ("زهرة" to "fleur"),
        "grass" to ("عشب" to "herbe"),
        "sky" to ("سماء" to "ciel"),
        "cloud" to ("سحابة" to "nuage"),
        "mountain" to ("جبل" to "montagne"),
        "sea" to ("بحر" to "mer"),
        "beach" to ("شاطئ" to "plage"),
        "water" to ("ماء" to "eau"),
        "river" to ("نهر" to "rivière"),
        "lake" to ("بحيرة" to "lac"),
        "sand" to ("رمل" to "sable"),
        "rock" to ("صخرة" to "rocher"),
        "snow" to ("ثلج" to "neige"),
        "garden" to ("حديقة" to "jardin"),
        "forest" to ("غابة" to "forêt"),
        // animals
        "dog" to ("كلب" to "chien"),
        "cat" to ("قطة" to "chat"),
        "bird" to ("طائر" to "oiseau"),
        "horse" to ("حصان" to "cheval"),
        "cow" to ("بقرة" to "vache"),
        "sheep" to ("خروف" to "mouton"),
        "animal" to ("حيوان" to "animal"),
        "pet" to ("حيوان أليف" to "animal de compagnie"),
        // furniture and objects
        "chair" to ("كرسي" to "chaise"),
        "table" to ("طاولة" to "table"),
        "couch" to ("أريكة" to "canapé"),
        "bed" to ("سرير" to "lit"),
        "desk" to ("مكتب" to "bureau"),
        "shelf" to ("رف" to "étagère"),
        "lamp" to ("مصباح" to "lampe"),
        "furniture" to ("أثاث" to "meuble"),
        "television" to ("تلفاز" to "télévision"),
        "computer" to ("حاسوب" to "ordinateur"),
        "laptop" to ("حاسوب محمول" to "ordinateur portable"),
        "mobile phone" to ("هاتف" to "téléphone"),
        "telephone" to ("هاتف" to "téléphone"),
        "book" to ("كتاب" to "livre"),
        "bottle" to ("زجاجة" to "bouteille"),
        "cup" to ("كوب" to "tasse"),
        "mug" to ("قدح" to "mug"),
        "glass" to ("كأس" to "verre"),
        "plate" to ("صحن" to "assiette"),
        "bowl" to ("وعاء" to "bol"),
        "fork" to ("شوكة" to "fourchette"),
        "spoon" to ("ملعقة" to "cuillère"),
        "knife" to ("سكين" to "couteau"),
        "bag" to ("حقيبة" to "sac"),
        "backpack" to ("حقيبة ظهر" to "sac à dos"),
        "shoe" to ("حذاء" to "chaussure"),
        "hat" to ("قبعة" to "chapeau"),
        "glasses" to ("نظارات" to "lunettes"),
        "clothing" to ("ملابس" to "vêtements"),
        "shirt" to ("قميص" to "chemise"),
        "toy" to ("لعبة" to "jouet"),
        "clock" to ("ساعة" to "horloge"),
        "key" to ("مفتاح" to "clé"),
        "umbrella" to ("مظلة" to "parapluie"),
        "box" to ("صندوق" to "boîte"),
        "paper" to ("ورقة" to "papier"),
        "mirror" to ("مرآة" to "miroir"),
        "sink" to ("مغسلة" to "évier"),
        "toilet" to ("مرحاض" to "toilettes"),
        "refrigerator" to ("ثلاجة" to "réfrigérateur"),
        "oven" to ("فرن" to "four"),
        "electronics" to ("أجهزة إلكترونية" to "appareils électroniques"),
        "tableware" to ("أدوات المائدة" to "vaisselle"),
        // food
        "food" to ("طعام" to "nourriture"),
        "fruit" to ("فاكهة" to "fruit"),
        "vegetable" to ("خضروات" to "légumes"),
        "bread" to ("خبز" to "pain"),
        "cake" to ("كعكة" to "gâteau"),
        "coffee" to ("قهوة" to "café"),
        "pizza" to ("بيتزا" to "pizza"),
        "dish" to ("طبق" to "plat"),
        "drink" to ("مشروب" to "boisson"),
        "text" to ("نص" to "texte"),
        // extra names used by the object detector
        "fire hydrant" to ("صنبور حريق" to "borne d'incendie"),
        "stop sign" to ("إشارة قف" to "panneau stop"),
        "parking meter" to ("عداد مواقف" to "parcmètre"),
        "bench" to ("مقعد" to "banc"),
        "elephant" to ("فيل" to "éléphant"),
        "bear" to ("دب" to "ours"),
        "zebra" to ("حمار وحشي" to "zèbre"),
        "giraffe" to ("زرافة" to "girafe"),
        "handbag" to ("حقيبة يد" to "sac à main"),
        "tie" to ("ربطة عنق" to "cravate"),
        "suitcase" to ("حقيبة سفر" to "valise"),
        "frisbee" to ("قرص طائر" to "frisbee"),
        "skis" to ("زلاجات" to "skis"),
        "snowboard" to ("لوح تزلج على الثلج" to "snowboard"),
        "sports ball" to ("كرة" to "ballon"),
        "kite" to ("طائرة ورقية" to "cerf-volant"),
        "baseball bat" to ("مضرب" to "batte"),
        "baseball glove" to ("قفاز" to "gant"),
        "skateboard" to ("لوح تزلج" to "skateboard"),
        "surfboard" to ("لوح ركوب الأمواج" to "planche de surf"),
        "tennis racket" to ("مضرب تنس" to "raquette de tennis"),
        "wine glass" to ("كأس" to "verre à vin"),
        "banana" to ("موزة" to "banane"),
        "apple" to ("تفاحة" to "pomme"),
        "sandwich" to ("ساندويتش" to "sandwich"),
        "orange" to ("برتقالة" to "orange"),
        "broccoli" to ("بروكلي" to "brocoli"),
        "carrot" to ("جزرة" to "carotte"),
        "hot dog" to ("هوت دوغ" to "hot-dog"),
        "donut" to ("دونات" to "beignet"),
        "potted plant" to ("نبتة في أصيص" to "plante en pot"),
        "dining table" to ("طاولة طعام" to "table à manger"),
        "tv" to ("تلفاز" to "télévision"),
        "mouse" to ("فأرة حاسوب" to "souris"),
        "remote" to ("جهاز تحكم" to "télécommande"),
        "keyboard" to ("لوحة مفاتيح" to "clavier"),
        "cell phone" to ("هاتف" to "téléphone"),
        "microwave" to ("ميكروويف" to "micro-ondes"),
        "toaster" to ("محمصة" to "grille-pain"),
        "vase" to ("مزهرية" to "vase"),
        "scissors" to ("مقص" to "ciseaux"),
        "teddy bear" to ("دمية دب" to "ours en peluche"),
        "hair drier" to ("مجفف شعر" to "sèche-cheveux"),
        "toothbrush" to ("فرشاة أسنان" to "brosse à dents")
    )

    // Labels that say nothing useful to a blind person.
    private val noise: Set<String> = setOf(
        "photograph", "photography", "image", "snapshot", "picture frame", "pattern", "material property",
        "font", "rectangle", "circle", "design", "art", "event", "fun", "space", "macro photography",
        "close-up", "texture", "line", "parallel", "monochrome", "black", "white", "black and white",
        "technology", "recreation", "leisure", "vacation", "tints and shades", "happy", "smile", "gesture",
        "tourism", "skin", "arm", "leg", "neck", "finger", "thumb", "shoulder", "chin", "forehead",
        "eyebrow", "eyelash", "cheek", "nose", "mouth", "lip", "jaw", "hairstyle", "hair",
        "facial expression", "human body", "human", "muscle", "joint", "thigh", "abdomen", "chest",
        "sleeve", "selfie", "eye", "ear", "flesh", "organ", "tableware", "metal", "plastic", "wood",
        "atmosphere", "daytime", "horizon", "dusk", "dawn", "sunset", "sunrise", "afterglow", "sunlight",
        "atmospheric phenomenon", "red sky at morning", "blue", "azure", "night", "morning", "evening",
        "electric blue", "aqua", "turquoise", "calm", "nature", "natural landscape", "landscape"
    )

    // Sky and walkable surfaces: nothing to bump into, so never reported as an object or a danger.
    private val sky: Set<String> = setOf("sky", "cloud", "cumulus", "overcast")
    private val background: Set<String> = sky + setOf(
        "ceiling", "floor", "flooring", "ground", "asphalt", "road surface", "road", "street",
        "sidewalk", "pavement", "tarmac", "grass", "lawn", "sand", "snow"
    )

    // Things that are dangerous to walk into when they are close.
    private val hazards: Set<String> = setOf(
        "car", "vehicle", "motor vehicle", "land vehicle", "bus", "truck", "van", "taxi",
        "motorcycle", "bicycle", "train", "stairs", "wheel", "tire", "tractor", "rickshaw", "unicycle",
        "ambulance", "limousine", "golf cart", "snowmobile", "pole", "staircase", "escalator"
    )

    /**
     * Name in the chosen language. Hand-written list first, then the offline translator (any English word).
     * Blocking when it has to translate: call from a background thread. Falls back to the English label.
     */
    fun name(ctx: Context, en: String): String {
        val key = en.lowercase()
        val french = Lang.code(ctx) == Lang.FR
        val p = words[key] ?: VocabExtra.words[key]
        if (p != null) return if (french) p.second else p.first
        return Translations.translate(en, french) ?: en
    }

    fun isNoise(en: String): Boolean = en.lowercase().let { it in noise || it in VocabExtra.noise }

    fun isKnown(en: String): Boolean = en.lowercase().let { it in words || it in VocabExtra.words }

    fun isHazard(en: String): Boolean = en.lowercase() in hazards

    fun isSky(en: String): Boolean = en.lowercase() in sky

    fun isBackground(en: String): Boolean = en.lowercase() in background
}
