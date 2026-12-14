package com.example.data

internal object RegionalNameBank {

    data class NamePool(
        val maleFirst: List<String>,
        val femaleFirst: List<String>,
        val last: List<String>,
        val locale: String
    )

    private val isoNamePools: Map<String, NamePool> = mapOf(
        // South Asia
        "BD" to NamePool(
            maleFirst = listOf("Tanvir", "Rahim", "Rakib", "Arif", "Imran", "Sakib", "Fahim", "Nayeem", "Sojib", "Shohel", "Arman", "Tanmoy", "Joy", "Mehedi", "Rubel", "Shaheen", "Rashed", "Tariq", "Mahmud", "Sajid"),
            femaleFirst = listOf("Nusrat", "Sadia", "Tasnim", "Farhana", "Mim", "Sumaiya", "Jannat", "Tania", "Lamia", "Sharmin", "Ritu", "Nadia", "Mahi", "Fariha", "Sabina", "Samira", "Tamanna", "Ayesha", "Sultana", "Monira"),
            last = listOf("Ahmed", "Islam", "Hasan", "Rahman", "Hossain", "Chowdhury", "Talukder", "Sarker", "Khan", "Mollah", "Uddin", "Khandaker", "Bhuiyan", "Patwary", "Siddique", "Karim", "Akter", "Kabir", "Haque", "Mahmud"),
            locale = "bn_IN"
        ),
        "IN" to NamePool(
            maleFirst = listOf("Aarav", "Rahul", "Amit", "Vikram", "Rohan", "Abhishek", "Vikas", "Sanjay", "Ajay", "Manish", "Deepak", "Sunil", "Ankit", "Sachin", "Vivek", "Nitin", "Karan", "Arjun", "Siddharth", "Pranav"),
            femaleFirst = listOf("Priya", "Ananya", "Pooja", "Neha", "Kavita", "Sneha", "Divya", "Riya", "Shreya", "Aditi", "Meera", "Aishwarya", "Nisha", "Sonia", "Komal", "Swati", "Isha", "Kriti", "Simran", "Pallavi"),
            last = listOf("Sharma", "Verma", "Gupta", "Singh", "Kumar", "Patel", "Reddy", "Mehta", "Yadav", "Mishra", "Jha", "Thakur", "Joshi", "Bansal", "Sen", "Roy", "Das", "Nair", "Iyer", "Kapoor"),
            locale = "hi_IN"
        ),
        "PK" to NamePool(
            maleFirst = listOf("Muhammad", "Ali", "Usman", "Bilal", "Hamza", "Zain", "Omer", "Fahad", "Danyal", "Farhan", "Hassan", "Saad", "Talha", "Waqas", "Zubair", "Yasir", "Noman", "Adnan", "Kamran", "Salman"),
            femaleFirst = listOf("Ayesha", "Fatima", "Zainab", "Hira", "Sana", "Maria", "Maham", "Amina", "Iqra", "Nida", "Kiran", "Sadia", "Maryam", "Laiba", "Alina", "Bushra", "Fiza", "Hina", "Nimra", "Zoya"),
            last = listOf("Khan", "Malik", "Butt", "Awan", "Sheikh", "Qureshi", "Chaudhry", "Siddiqui", "Ansari", "Mirza", "Baig", "Syed", "Raza", "Nadeem", "Iqbal", "Farooq", "Akhtar", "Tariq", "Javed", "Mahmood"),
            locale = "ur_PK"
        ),
        "NP" to NamePool(
            maleFirst = listOf("Aarav", "Bikash", "Dipesh", "Nabin", "Prakash", "Ramesh", "Sagar", "Santosh", "Suman", "Suresh", "Bishal", "Kiran", "Manoj", "Rajan", "Roshan", "Sandesh"),
            femaleFirst = listOf("Aasha", "Anjali", "Bina", "Gita", "Kabita", "Laxmi", "Manisha", "Pooja", "Pratiksha", "Sabita", "Sita", "Sunita", "Shristi", "Nisha", "Roshni", "Srijana"),
            last = listOf("Adhikari", "Basnet", "Bhattarai", "Chhetri", "Gurung", "Karki", "Khadka", "Lama", "Magar", "Paudel", "Rai", "Shrestha", "Tamang", "Thapa", "Subedi", "Ghimire"),
            locale = "ne_NP"
        ),
        "LK" to NamePool(
            maleFirst = listOf("Kasun", "Nuwan", "Chathura", "Dilan", "Tharindu", "Lahiru", "Hasitha", "Isuru", "Kushan", "Madushan", "Nalin", "Pasindu", "Ruwan", "Sahan", "Udaya", "Vimukthi"),
            femaleFirst = listOf("Anushka", "Chamari", "Dilani", "Gayani", "Harshani", "Ishara", "Kavindi", "Madhavi", "Nadeesha", "Pavithra", "Rashmi", "Sanduni", "Thilini", "Upeksha", "Yashodha", "Malsha"),
            last = listOf("Perera", "Fernando", "Silva", "De Silva", "Bandara", "Jayawardena", "Wickramasinghe", "Rajapaksa", "Senanayake", "Ranasinghe", "Gunasekara", "Herath", "Dissanayake", "Ratnayake"),
            locale = "si_LK"
        ),
        "AF" to NamePool(
            maleFirst = listOf("Ahmad", "Farhad", "Hamid", "Jawed", "Karim", "Mansoor", "Mustafa", "Nabil", "Omid", "Qais", "Ramin", "Sami", "Tariq", "Wahid", "Yama", "Zubair"),
            femaleFirst = listOf("Ariana", "Bahara", "Freshta", "Hadia", "Laila", "Madina", "Mariam", "Nadia", "Parwana", "Roya", "Sahar", "Salma", "Shabnam", "Sima", "Soraya", "Zuhra"),
            last = listOf("Ahmadi", "Azizi", "Barakzai", "Farooqi", "Habibi", "Hashimi", "Karimi", "Mohammadi", "Noori", "Popal", "Rahimi", "Safi", "Sharifi", "Stanikzai", "Wardak", "Zadran"),
            locale = "fa_AF"
        ),

        // Southeast & East Asia
        "ID" to NamePool(
            maleFirst = listOf("Agus", "Budi", "Eko", "Joko", "Rian", "Reza", "Dimas", "Fajar", "Bayu", "Hadi", "Rahmat", "Wahyu", "Putra", "Rizki", "Surya", "Dedi", "Ahmad", "Yoga", "Galih", "Indra"),
            femaleFirst = listOf("Siti", "Dewi", "Putri", "Ayu", "Rina", "Lestari", "Nadia", "Wulan", "Fitri", "Ratna", "Indah", "Maya", "Yanti", "Nisa", "Sari", "Mega", "Dian", "Rani", "Intan", "Tika"),
            last = listOf("Pratama", "Saputra", "Wijaya", "Santoso", "Kusuma", "Hidayat", "Nugroho", "Setiawan", "Utomo", "Wibowo", "Hartono", "Gunawan", "Susanto", "Permana", "Kurniawan", "Pangestu", "Maulana", "Siregar", "Nasution", "Halim"),
            locale = "id_ID"
        ),
        "MY" to NamePool(
            maleFirst = listOf("Amir", "Aiman", "Danish", "Farhan", "Hafiz", "Hakim", "Haris", "Irfan", "Izwan", "Khairul", "Luqman", "Nabil", "Syafiq", "Zaki", "Firdaus", "Azlan"),
            femaleFirst = listOf("Aina", "Aisyah", "Amira", "Farah", "Hana", "Izzah", "Nabila", "Nadiah", "Nur", "Nurul", "Qistina", "Siti", "Sofea", "Syahirah", "Yasmin", "Zulaikha"),
            last = listOf("Abdullah", "Ahmad", "Ali", "Aziz", "Bakar", "Hassan", "Ibrahim", "Ismail", "Kamal", "Karim", "Mahmud", "Mansor", "Mohamed", "Omar", "Rahman", "Razak"),
            locale = "ms_MY"
        ),
        "VN" to NamePool(
            maleFirst = listOf("Minh", "Tuan", "Huy", "Nam", "Duc", "Hoang", "Quang", "Hung", "Dung", "Long", "Khanh", "Trung", "Phuc", "Dat", "Khang", "Hieu", "Hai", "Thanh", "Viet", "Cuong"),
            femaleFirst = listOf("Linh", "Huong", "Thao", "Trang", "Ngoc", "Phuong", "Anh", "Lan", "Mai", "Hoa", "Nhung", "Quynh", "Vy", "Thu", "Yen", "Chi", "Ha", "Diem", "Hanh", "Nga"),
            last = listOf("Nguyen", "Tran", "Le", "Pham", "Hoang", "Huynh", "Phan", "Vu", "Vo", "Dang", "Bui", "Do", "Ho", "Ngo", "Duong", "Ly", "Truong", "Dinh", "Doan", "Lam"),
            locale = "vi_VN"
        ),
        "TH" to NamePool(
            maleFirst = listOf("Somchai", "Somsak", "Surachai", "Prasert", "Anan", "Arthit", "Kitti", "Narong", "Thanawat", "Saran", "Natthaphong", "Thanapon", "Chatchai", "Kamon", "Thanakorn", "Wanchai"),
            femaleFirst = listOf("Siriporn", "Kannika", "Nattaporn", "Pimchanok", "Ploy", "Narumon", "Suwanna", "Chutima", "Kanya", "Apinya", "Wipawee", "Nonglak", "Patcharin", "Jintana", "Monthira", "Rattanaporn"),
            last = listOf("Srisuk", "Jaidee", "Wongsuwan", "Suksom", "Thongchai", "Charoen", "Phuangmalai", "Boonma", "Srichai", "Inthra", "Sirisak", "Khumthong", "Sukjai", "Saengthong", "Chaiyan", "Prasong"),
            locale = "th_TH"
        ),
        "PH" to NamePool(
            maleFirst = listOf("Juan", "Jose", "Francisco", "Antonio", "Manuel", "Carlos", "Luis", "Miguel", "Ramon", "Gabriel", "Rafael", "Eduardo", "Fernando", "Ricardo", "Jorge", "Christian", "Mark", "Joshua", "Angelo", "Jericho"),
            femaleFirst = listOf("Maria", "Angela", "Camille", "Patricia", "Andrea", "Bea", "Bianca", "Clarisse", "Danica", "Erika", "Jasmine", "Joy", "Katrina", "Kristine", "Lovely", "Mae", "Michelle", "Nicole", "Princess", "Rose"),
            last = listOf("Santos", "Reyes", "Cruz", "Bautista", "Ocampo", "Aquino", "Garcia", "Mendoza", "Torres", "Fernandez", "Villanueva", "Ramos", "Castro", "Rivera", "Pascual", "Soriano", "Mercado", "Salazar", "Navarro", "De Leon"),
            locale = "tl_PH"
        ),
        "MM" to NamePool(
            maleFirst = listOf("Aung", "Kyaw", "Min", "Htet", "Zaw", "Thura", "Ko", "Myo", "Nay", "Phyo", "Pyae", "Sai", "Thet", "Wai", "Ye", "Zin"),
            femaleFirst = listOf("Aye", "Chit", "Ei", "Hnin", "Hla", "Khin", "May", "Moe", "Myat", "Nandar", "Nwe", "Phyu", "Su", "Thandar", "Thin", "Wint"),
            last = listOf("Aung", "Hlaing", "Htwe", "Kyaw", "Lwin", "Maung", "Min", "Myint", "Naing", "Oo", "San", "Soe", "Thein", "Thu", "Tun", "Win"),
            locale = "my_MM"
        ),
        "KH" to NamePool(
            maleFirst = listOf("Bora", "Chann", "Dara", "Kosal", "Makara", "Narin", "Pich", "Rith", "Sovann", "Sokha", "Sopheak", "Vannak", "Veasna", "Vichea", "Visal", "Vuthy"),
            femaleFirst = listOf("Bopha", "Chantrea", "Devi", "Kalyane", "Kunthea", "Leakhena", "Malis", "Nary", "Neary", "Phalla", "Rachana", "Rathana", "Sophy", "Sovanna", "Srey", "Thida"),
            last = listOf("Chhim", "Chhun", "Hem", "Heng", "Keo", "Kheng", "Khim", "Kong", "Lim", "Ly", "Mao", "Meas", "Nhem", "Ouk", "Phan", "Sok"),
            locale = "km_KH"
        ),
        "CN" to NamePool(
            maleFirst = listOf("Wei", "Jie", "Hao", "Lei", "Jun", "Ming", "Qiang", "Yang", "Bo", "Chao", "Dong", "Feng", "Gang", "Jian", "Peng", "Tao"),
            femaleFirst = listOf("Fang", "Jing", "Li", "Min", "Na", "Ping", "Qing", "Ting", "Xia", "Yan", "Ying", "Yue", "Zhen", "Mei", "Lan", "Hui"),
            last = listOf("Wang", "Li", "Zhang", "Liu", "Chen", "Yang", "Huang", "Zhao", "Wu", "Zhou", "Xu", "Sun", "Ma", "Zhu", "Hu", "Guo"),
            locale = "zh_CN"
        ),
        "TW" to NamePool(
            maleFirst = listOf("Yu-Chen", "Po-Hao", "Chia-Hao", "Wei-Ting", "Kuan-Yu", "Che-Wei", "Chih-Hao", "Tzu-Hao", "Ming-Che", "Cheng-Han", "Yen-Ting", "Hao-Ran"),
            femaleFirst = listOf("Yu-Ting", "Chia-Ying", "Pei-Shan", "Yi-Ting", "Shu-Ting", "Hsin-Yi", "Ya-Ting", "Wan-Ting", "Yi-Chun", "Shih-Han", "Ching-Yi", "Tzu-Yu"),
            last = listOf("Chen", "Lin", "Huang", "Chang", "Lee", "Wang", "Wu", "Liu", "Tsai", "Yang", "Hsu", "Cheng"),
            locale = "zh_TW"
        ),
        "HK" to NamePool(
            maleFirst = listOf("Ka-Ho", "Chi-Ho", "Wing-Kit", "Ho-Yin", "Tsz-Hin", "Lok-Hin", "Chun-Kit", "Wai-Kin", "Siu-Ming", "Jason", "Kevin", "Anson"),
            femaleFirst = listOf("Wing-Yan", "Ka-Yan", "Sze-Wing", "Hoi-Yan", "Tsz-Yan", "Lok-Yee", "Man-Yee", "Wai-Ting", "Chloe", "Natalie", "Cherry", "Vivian"),
            last = listOf("Chan", "Lee", "Cheung", "Wong", "Lau", "Leung", "Ng", "Ho", "Lam", "Cheng", "Yeung", "Chow"),
            locale = "zh_HK"
        ),
        "JP" to NamePool(
            maleFirst = listOf("Haruto", "Ren", "Yuto", "Sota", "Minato", "Kaito", "Riku", "Hinata", "Koki", "Takumi", "Daiki", "Kenta", "Shota", "Kenji", "Ryota", "Yuki"),
            femaleFirst = listOf("Yui", "Hina", "Aoi", "Sakura", "Mio", "Mei", "Yuna", "Koharu", "Rina", "Akari", "Saki", "Haruka", "Ayaka", "Nanami", "Honoka", "Kana"),
            last = listOf("Sato", "Suzuki", "Takahashi", "Tanaka", "Watanabe", "Ito", "Yamamoto", "Nakamura", "Kobayashi", "Kato", "Yoshida", "Yamada", "Sasaki", "Yamaguchi", "Matsumoto", "Inoue"),
            locale = "ja_JP"
        ),
        "KR" to NamePool(
            maleFirst = listOf("Minjun", "Seojun", "Doyun", "Jiho", "Jiwon", "Hyunwoo", "Junseo", "Seungmin", "Taeyang", "Jungkook", "Minho", "Sungmin", "Jaehyun", "Donghyun", "Seokjin", "Kyungho"),
            femaleFirst = listOf("Seoyeon", "Seoyun", "Jiwoo", "Seohyun", "Minseo", "Hayun", "Jieun", "Sooyoung", "Yuna", "Eunbi", "Chaeyoung", "Hyejin", "Dahyun", "Jisoo", "Yeji", "Subin"),
            last = listOf("Kim", "Lee", "Park", "Choi", "Jung", "Kang", "Cho", "Yoon", "Jang", "Lim", "Han", "Oh", "Seo", "Shin", "Kwon", "Hwang"),
            locale = "ko_KR"
        ),

        // Middle East & North Africa
        "EG" to NamePool(
            maleFirst = listOf("Ahmed", "Mohamed", "Mahmoud", "Youssef", "Mostafa", "Omar", "Karim", "Tarek", "Khaled", "Amr", "Hossam", "Sherif", "Eslam", "Walid", "Hazem", "Ayman"),
            femaleFirst = listOf("Fatma", "Mariam", "Nour", "Salma", "Aya", "Hoda", "Yasmin", "Mona", "Dina", "Rania", "Nada", "Sara", "Reem", "Heba", "Noha", "Esraa"),
            last = listOf("Hassan", "Ali", "Ibrahim", "El-Sayed", "Mansour", "Farouk", "Soliman", "Salem", "Fathy", "Gamal", "Nasser", "Hamdy", "Samir", "Adel", "Refaat", "Metwally"),
            locale = "ar_AR"
        ),
        "MA" to NamePool(
            maleFirst = listOf("Youssef", "Hamza", "Amine", "Mehdi", "Othmane", "Ayoub", "Zakaria", "Soufiane", "Karim", "Rachid", "Anass", "Badr", "Marouane", "Tarik", "Walid", "Imad"),
            femaleFirst = listOf("Salma", "Kenza", "Meryem", "Imane", "Chaimae", "Ikram", "Zineb", "Ghita", "Nadia", "Soukaina", "Hajar", "Khadija", "Rania", "Yasmine", "Noura", "Lina"),
            last = listOf("El Amrani", "Bennani", "Tazi", "Berrada", "Alami", "Idrissi", "Chraibi", "Benjelloun", "Filali", "Fassi", "Lahlou", "Kadiri", "Tahiri", "Mansouri", "Zouhair", "Sbai"),
            locale = "ar_AR"
        ),
        "DZ" to NamePool(
            maleFirst = listOf("Mohamed", "Amine", "Yacine", "Karim", "Sofiane", "Walid", "Bilal", "Adel", "Mehdi", "Nabil", "Riad", "Farid", "Mourad", "Samir", "Tarek", "Youcef"),
            femaleFirst = listOf("Amira", "Meriem", "Yasmine", "Sarah", "Ines", "Kenza", "Lina", "Lynda", "Manel", "Nour", "Rania", "Sabrina", "Sihem", "Warda", "Zineb", "Imane"),
            last = listOf("Benali", "Brahimi", "Boudjemaa", "Mansouri", "Saadi", "Khelifi", "Cherif", "Haddad", "Belkacem", "Ziani", "Bouchareb", "Rahmani", "Meziane", "Bouzid", "Mekki", "Ait"),
            locale = "ar_AR"
        ),
        "TN" to NamePool(
            maleFirst = listOf("Ahmed", "Youssef", "Aziz", "Mehdi", "Amine", "Seif", "Oussama", "Bilel", "Firas", "Ghassen", "Hamza", "Iheb", "Malek", "Nizar", "Rami", "Wassim"),
            femaleFirst = listOf("Amira", "Cyrine", "Eya", "Ines", "Maram", "Mariem", "Molka", "Nour", "Oumaima", "Rania", "Sarra", "Yasmine", "Zeineb", "Dorra", "Faten", "Khaoula"),
            last = listOf("Ben Salah", "Trabelsi", "Gharbi", "Jaziri", "Khelil", "Mansouri", "Mejri", "Miled", "Nasri", "Rebai", "Sassi", "Sellami", "Toumi", "Ayari", "Bouazizi", "Hammami"),
            locale = "ar_AR"
        ),
        "SA" to NamePool(
            maleFirst = listOf("Abdullah", "Fahad", "Faisal", "Khalid", "Mohammed", "Nasser", "Omar", "Saad", "Salman", "Sultan", "Tariq", "Turki", "Waleed", "Yasser", "Bandar", "Abdulaziz"),
            femaleFirst = listOf("Alia", "Amira", "Dalal", "Ghada", "Hessa", "Lama", "Maha", "Noura", "Reem", "Sara", "Shahad", "Wafa", "Yara", "Abeer", "Bayan", "Joud"),
            last = listOf("Al-Qahtani", "Al-Otaibi", "Al-Ghamdi", "Al-Zahrani", "Al-Harbi", "Al-Shehri", "Al-Dosari", "Al-Mutairi", "Al-Subaie", "Al-Anazi", "Al-Shammari", "Al-Amri", "Al-Maliki", "Al-Mansour"),
            locale = "ar_AR"
        ),
        "AE" to NamePool(
            maleFirst = listOf("Ahmed", "Ali", "Hamdan", "Khalifa", "Majid", "Mohammed", "Obaid", "Omar", "Rashid", "Saeed", "Saif", "Sultan", "Tariq", "Zayed", "Mansoor", "Abdulla"),
            femaleFirst = listOf("Alia", "Amna", "Ayesha", "Fatima", "Hessa", "Latifa", "Maitha", "Mariam", "Meera", "Moza", "Noura", "Reem", "Salama", "Shamma", "Sheikha", "Mouza"),
            last = listOf("Al Maktoum", "Al Nahyan", "Al Qasimi", "Al Suwaidi", "Al Nuaimi", "Al Ketbi", "Al Mazrouei", "Al Shamsi", "Al Dhaheri", "Al Muhairi", "Al Zaabi", "Al Mansoori"),
            locale = "ar_AR"
        ),
        "IQ" to NamePool(
            maleFirst = listOf("Ali", "Hassan", "Hussein", "Mustafa", "Haider", "Mohammed", "Ahmed", "Zaid", "Karrar", "Sajjad", "Abbas", "Muntadher", "Yousif", "Baqir", "Saif", "Ammar"),
            femaleFirst = listOf("Zainab", "Fatima", "Zahraa", "Noor", "Hawraa", "Maryam", "Huda", "Aya", "Banin", "Duha", "Ghufran", "Kawthar", "Mina", "Ruqayya", "Safa", "Tabarak"),
            last = listOf("Al-Ali", "Al-Bayati", "Al-Dulaimi", "Al-Jabouri", "Al-Janabi", "Al-Khafaji", "Al-Maliki", "Al-Moussawi", "Al-Obaidi", "Al-Rubaye", "Al-Samarrai", "Al-Shamari", "Al-Tamimi", "Al-Zaidi"),
            locale = "ar_AR"
        ),
        "TR" to NamePool(
            maleFirst = listOf("Mehmet", "Mustafa", "Ahmet", "Ali", "Hüseyin", "Hasan", "İbrahim", "Murat", "Emre", "Burak", "Yusuf", "Can", "Kerem", "Furkan", "Enes", "Onur"),
            femaleFirst = listOf("Zeynep", "Elif", "Ayşe", "Fatma", "Merve", "Ece", "Esra", "Büşra", "Seda", "Derya", "Melis", "Selin", "Ceren", "İrem", "Gamze", "Yağmur"),
            last = listOf("Yılmaz", "Kaya", "Demir", "Çelik", "Şahin", "Yıldız", "Yıldırım", "Öztürk", "Aydın", "Özdemir", "Arslan", "Doğan", "Kılıç", "Aslan", "Çetin", "Kara"),
            locale = "tr_TR"
        ),
        "IR" to NamePool(
            maleFirst = listOf("Ali", "Reza", "Mohammad", "Hossein", "Amir", "Mehdi", "Saeed", "Pouya", "Kian", "Arash", "Babak", "Farhad", "Hamid", "Navid", "Omid", "Sina"),
            femaleFirst = listOf("Zahra", "Fatemeh", "Maryam", "Sara", "Narges", "Parisa", "Shirin", "Mina", "Leila", "Nazanin", "Sahar", "Mahsa", "Niloufar", "Roya", "Sadaf", "Tara"),
            last = listOf("Mohammadi", "Hosseini", "Ahmadi", "Karimi", "Moradi", "Rezaei", "Mousavi", "Rahimi", "Jafari", "Sadeghi", "Hashemi", "Heydari", "Alizadeh", "Kazemi", "Ghasemi", "Soleimani"),
            locale = "fa_IR"
        ),

        // Sub-Saharan Africa (Francophone, Anglophone, Lusophone, Cushitic)
        "GN" to NamePool(
            maleFirst = listOf("Mamadou", "Ibrahima", "Ousmane", "Alpha", "Amadou", "Sékou", "Thierno", "Boubacar", "Abdoulaye", "Lamine", "Mohamed", "Fodé", "Moussa", "Souleymane", "Aboubacar", "Aly", "Alhassane", "Cheick", "Daouda", "Sidy"),
            femaleFirst = listOf("Fatoumata", "Mariama", "Aïssatou", "Kadiatou", "Aminata", "Hawa", "Bintou", "Djénabou", "Nafissatou", "Oumou", "Maimouna", "Saran", "Ramatoulaye", "Djeneba", "Fanta", "Kanny", "Mbalou", "Salimatou", "Tiguidanké", "Yarie"),
            last = listOf("Diallo", "Barry", "Bah", "Camara", "Sylla", "Keïta", "Touré", "Soumah", "Condé", "Bangoura", "Kouyaté", "Cissé", "Traoré", "Kaba", "Sangaré", "Diakité", "Konaté", "Fofana", "Diaby", "Baldé"),
            locale = "fr_FR"
        ),
        "SN" to NamePool(
            maleFirst = listOf("Mamadou", "Ibrahima", "Cheikh", "Ousmane", "Modou", "Pape", "Moussa", "Abdoulaye", "Babacar", "Lamine", "Serigne", "Alioune", "Samba", "Assane", "Malick", "El Hadji"),
            femaleFirst = listOf("Fatou", "Awa", "Aminata", "Mariama", "Ndeye", "Khady", "Aïssatou", "Coumba", "Mame", "Binta", "Dieynaba", "Ramatoulaye", "Astou", "Seynabou", "Adama", "Sokhna"),
            last = listOf("Diop", "Ndiaye", "Fall", "Diallo", "Gueye", "Faye", "Ba", "Sarr", "Seck", "Sow", "Cissé", "Mbaye", "Kane", "Sy", "Thiam", "Niang"),
            locale = "fr_FR"
        ),
        "CI" to NamePool(
            maleFirst = listOf("Kouassi", "Koffi", "Kouadio", "Yao", "Konan", "Aka", "Franck", "Jean-Luc", "Abdoulaye", "Seydou", "Adama", "Ibrahim", "Brou", "N'Guessan", "Gnahoré", "Didier"),
            femaleFirst = listOf("Aya", "Affoué", "Akissi", "Ahou", "Adjara", "Aminata", "Mariam", "Fatoumata", "Bintou", "Chantal", "Nadège", "Prisca", "Christelle", "Solange", "Marie-Claire", "Sandrine"),
            last = listOf("Koné", "Coulibaly", "Ouattara", "Traoré", "Bamba", "Diabaté", "Yao", "Kouassi", "Koffi", "N'Dri", "Touré", "Soro", "Kouamé", "Dembélé", "Sanogo", "Diomandé"),
            locale = "fr_FR"
        ),
        "ML" to NamePool(
            maleFirst = listOf("Amadou", "Moussa", "Modibo", "Seydou", "Oumar", "Ibrahim", "Souleymane", "Bakary", "Adama", "Boubacar", "Drissa", "Lassina", "Salif", "Sekou", "Yacouba", "Mahamadou"),
            femaleFirst = listOf("Aminata", "Fatoumata", "Kadiatou", "Djeneba", "Mariam", "Oumou", "Aïssata", "Rokia", "Hawa", "Sitan", "Bintou", "Fanta", "Assitan", "Maimouna", "Nana", "Salimata"),
            last = listOf("Traoré", "Coulibaly", "Diarra", "Keïta", "Konaté", "Sidibé", "Diallo", "Touré", "Maïga", "Cissé", "Sangaré", "Dembélé", "Samaké", "Bagayoko", "Kouyaté", "Doumbia"),
            locale = "fr_FR"
        ),
        "TG" to NamePool(
            maleFirst = listOf("Koffi", "Kodjo", "Komlan", "Kwami", "Kossi", "Yao", "Edem", "Mensah", "Atsu", "Mawuli", "Sena", "Dodji", "Tete", "Koku", "Ekoué", "Esso"),
            femaleFirst = listOf("Abra", "Adjo", "Afi", "Akossiwa", "Akoua", "Ame", "Ami", "Abla", "Essi", "Kafui", "Mawusi", "Sena", "Dzifa", "Yawa", "Mireille", "Delali"),
            last = listOf("Agbeko", "Amouzou", "Amevor", "Ayi", "Dogbe", "Edoh", "Foli", "Gaba", "Kouma", "Lawson", "Mensah", "Napo", "Olympio", "Soglo", "Tchalla", "Womé"),
            locale = "fr_FR"
        ),
        "CM" to NamePool(
            maleFirst = listOf("Jean", "Paul", "Samuel", "Eric", "Alain", "Christian", "Serge", "Patrick", "Brice", "Franck", "Hervé", "Rodrigue", "Achille", "Thierry", "Emmanuel", "Yannick"),
            femaleFirst = listOf("Marie", "Chantal", "Sandrine", "Nadine", "Carine", "Clarisse", "Monique", "Estelle", "Vanessa", "Cynthia", "Raissa", "Nathalie", "Solange", "Bernadette", "Mireille", "Diane"),
            last = listOf("Mbarga", "Atangana", "Ngo", "Kamga", "Fotso", "Tchoumi", "Nkono", "Eto'o", "Ndongo", "Biya", "Fokou", "Tamo", "Moukouri", "Nguema", "Abega", "Mvondo"),
            locale = "fr_FR"
        ),
        "MG" to NamePool(
            maleFirst = listOf("Hery", "Faly", "Andry", "Rija", "Nirina", "Tiana", "Mamy", "Rivo", "Lanto", "Solo", "Tojo", "Niry", "Tsiry", "Sitraka", "Tahina", "Toky", "Feno", "Zo", "Rado", "Haja"),
            femaleFirst = listOf("Fanja", "Voahangy", "Lalao", "Miora", "Vola", "Hanta", "Ony", "Fenitra", "Noro", "Lova", "Soa", "Sahondra", "Rova", "Mialy", "Tantely", "Bako", "Harisoa", "Aina", "Kanto", "Mirana"),
            last = listOf("Rakoto", "Randria", "Rasoa", "Rabe", "Razafy", "Andria", "Rajaona", "Ranaivo", "Rakotomalala", "Randrianarisoa", "Ravelo", "Rasolofo", "Raharison", "Ramanantsoa", "Ramaroson", "Ratovonirina"),
            locale = "fr_FR"
        ),
        "NG" to NamePool(
            maleFirst = listOf("Chinedu", "Emeka", "Tunde", "Ibrahim", "Olumide", "Musa", "Adebola", "Sadiq", "Uche", "Kelechi", "Segun", "Babajide", "Abubakar", "Femi", "Chukwuemeka", "Damilola"),
            femaleFirst = listOf("Ngozi", "Chioma", "Amina", "Funke", "Zainab", "Bolanle", "Chidinma", "Yemi", "Halima", "Nneka", "Tolu", "Ifeoma", "Kemi", "Aisha", "Adaeze", "Bukola"),
            last = listOf("Okafor", "Adeyemi", "Bello", "Balogun", "Eze", "Okonkwo", "Adebayo", "Nwosu", "Abiola", "Olawale", "Danjuma", "Mohammed", "Nwachukwu", "Ogunleye", "Ibrahim", "Suleiman"),
            locale = "en_US"
        ),
        "GH" to NamePool(
            maleFirst = listOf("Kwame", "Kofi", "Yaw", "Kojo", "Kwabena", "Kwaku", "Kwadwo", "Nana", "Emmanuel", "Samuel", "Daniel", "Prince", "Gideon", "Richmond", "Francis", "Michael"),
            femaleFirst = listOf("Akosua", "Abena", "Afia", "Ama", "Adwoa", "Akua", "Yaa", "Esi", "Gifty", "Comfort", "Abenaa", "Millicent", "Priscilla", "Sandra", "Grace", "Lydia"),
            last = listOf("Mensah", "Osei", "Boateng", "Owusu", "Appiah", "Agyemang", "Asante", "Amoah", "Frimpong", "Opoku", "Yeboah", "Boadu", "Antwi", "Danso", "Gyasi", "Kwarteng"),
            locale = "en_US"
        ),
        "KE" to NamePool(
            maleFirst = listOf("Brian", "Kevin", "Peter", "Samuel", "Kamau", "Kiprop", "Dennis", "Collins", "Ian", "Victor", "John", "David", "Daniel", "Wanjiru", "Mwangi", "Ochieng"),
            femaleFirst = listOf("Faith", "Mercy", "Wanjiku", "Akinyi", "Chebet", "Sharon", "Brenda", "Esther", "Grace", "Joyce", "Lilian", "Mary", "Purity", "Ann", "Beatrice", "Cynthia"),
            last = listOf("Mwangi", "Ochieng", "Otieno", "Njoroge", "Kipchoge", "Kamau", "Kariuki", "Omondi", "Wambui", "Mutua", "Kibet", "Ndegwa", "Wafula", "Kimani", "Githinji", "Chepkoech"),
            locale = "en_US"
        ),
        "ET" to NamePool(
            maleFirst = listOf("Dawit", "Abebe", "Bereket", "Samuel", "Tewodros", "Yonas", "Daniel", "Biruk", "Natnael", "Eyob", "Elias", "Henok", "Abel", "Biniyam", "Robel", "Yohannes"),
            femaleFirst = listOf("Tigist", "Mekdes", "Selam", "Hana", "Bethlehem", "Rahel", "Marta", "Eleni", "Mahlet", "Ruth", "Eden", "Lidya", "Meron", "Sara", "Tsehay", "Feven"),
            last = listOf("Tadesse", "Bekele", "Tesfaye", "Gebre", "Alemayehu", "Kebede", "Girma", "Haile", "Mekonnen", "Worku", "Assefa", "Desta", "Mulugeta", "Getachew", "Demissie", "Ayele"),
            locale = "en_US"
        ),
        "ZA" to NamePool(
            maleFirst = listOf("Thabo", "Sipho", "Kabelo", "Pieter", "Johan", "Bongani", "Luyanda", "Tshepo", "Sibusiso", "Willem", "Hendrik", "Kagiso", "Mandla", "Lwazi", "Nathi", "Mpumelelo"),
            femaleFirst = listOf("Lerato", "Nomsa", "Zanele", "Thandi", "Nomfundo", "Palesa", "Annelize", "Marike", "Buhle", "Ayanda", "Precious", "Lindiwe", "Naledi", "Mbali", "Sanele", "Khanyi"),
            last = listOf("Dlamini", "Nkosi", "Van der Merwe", "Botha", "Mokoena", "Ndlovu", "Khumalo", "Sithole", "Mahlangu", "Nel", "Pretorius", "Mabena", "Zuma", "Mthembu", "Molefe", "Joubert"),
            locale = "en_US"
        ),

        // Europe & Russia / CIS
        "RU" to NamePool(
            maleFirst = listOf("Alexander", "Dmitry", "Maxim", "Sergey", "Andrey", "Alexey", "Artem", "Ilya", "Kirill", "Mikhail", "Nikita", "Pavel", "Roman", "Evgeny", "Denis", "Ivan", "Vladislav", "Timur", "Egor", "Oleg"),
            femaleFirst = listOf("Anastasia", "Elena", "Olga", "Tatiana", "Natalia", "Ekaterina", "Maria", "Anna", "Irina", "Svetlana", "Daria", "Yulia", "Ksenia", "Victoria", "Polina", "Alina"),
            last = listOf("Ivanov", "Smirnov", "Kuznetsov", "Popov", "Vasiliev", "Petrov", "Sokolov", "Mikhailov", "Fedorov", "Morozov", "Volkov", "Alekseev", "Lebedev", "Semenov", "Egorov", "Pavlov", "Kozlov", "Stepanov", "Nikolaev", "Orlov"),
            locale = "ru_RU"
        ),
        "KZ" to NamePool(
            maleFirst = listOf("Alikhan", "Nursultan", "Dias", "Arman", "Timur", "Ruslan", "Yerlan", "Daniyar", "Askar", "Bauyrzhan", "Aidar", "Serik", "Marat", "Olzhas", "Samat", "Kairat"),
            femaleFirst = listOf("Aigerim", "Madina", "Dinara", "Aizhan", "Alina", "Dana", "Kamila", "Nazym", "Saltanat", "Saule", "Assel", "Karlygash", "Zarina", "Zhanna", "Amina", "Moldir"),
            last = listOf("Akhmetov", "Suleimenov", "Nazarbayev", "Kassymov", "Omarov", "Serikov", "Tulegenov", "Iskakov", "Bekturov", "Nurpeisov", "Zhumabayev", "Abdrakhmanov", "Kuanyshev", "Sadykov"),
            locale = "ru_RU"
        ),
        "UA" to NamePool(
            maleFirst = listOf("Oleksandr", "Andriy", "Dmytro", "Serhiy", "Volodymyr", "Maksym", "Artem", "Ivan", "Taras", "Bogdan", "Mykola", "Yevhen", "Vitaliy", "Ihor", "Viktor", "Yuriy"),
            femaleFirst = listOf("Olena", "Oksana", "Iryna", "Tetyana", "Nataliya", "Anna", "Kateryna", "Anastasiya", "Yuliya", "Svitlana", "Mariya", "Viktoriya", "Alina", "Daryna", "Sofiya", "Olha"),
            last = listOf("Shevchenko", "Melnyk", "Kovalenko", "Bondarenko", "Boyko", "Tkachenko", "Kravchenko", "Kovalchuk", "Oliynyk", "Polishchuk", "Moroz", "Savchenko", "Rudenko", "Lysenko"),
            locale = "uk_UA"
        ),
        "GB" to NamePool(
            maleFirst = listOf("Oliver", "George", "Harry", "Noah", "Jack", "Leo", "Arthur", "Muhammad", "Oscar", "Charlie", "Henry", "Thomas", "James", "William", "Alfie", "Freddie"),
            femaleFirst = listOf("Olivia", "Amelia", "Isla", "Ava", "Mia", "Ivy", "Lily", "Isabella", "Rosie", "Sophia", "Grace", "Freya", "Emily", "Charlotte", "Poppy", "Ella"),
            last = listOf("Smith", "Jones", "Taylor", "Brown", "Williams", "Wilson", "Johnson", "Davies", "Robinson", "Wright", "Thompson", "Evans", "Walker", "White", "Roberts", "Green"),
            locale = "en_GB"
        ),
        "DE" to NamePool(
            maleFirst = listOf("Lukas", "Leon", "Maximilian", "Jonas", "Felix", "Paul", "Tim", "Julian", "Finn", "Elias", "Noah", "Moritz", "Niklas", "Jan", "Tobias", "Sebastian"),
            femaleFirst = listOf("Mia", "Emma", "Hannah", "Sofia", "Anna", "Lea", "Emilia", "Lina", "Marie", "Lena", "Sarah", "Laura", "Julia", "Katharina", "Johanna", "Clara"),
            last = listOf("Müller", "Schmidt", "Schneider", "Fischer", "Weber", "Meyer", "Wagner", "Becker", "Schulz", "Hoffmann", "Schäfer", "Koch", "Bauer", "Richter", "Klein", "Wolf"),
            locale = "de_DE"
        ),
        "FR" to NamePool(
            maleFirst = listOf("Lucas", "Gabriel", "Léo", "Raphaël", "Arthur", "Louis", "Jules", "Adam", "Hugo", "Thomas", "Nathan", "Enzo", "Maxime", "Antoine", "Alexandre", "Nicolas"),
            femaleFirst = listOf("Emma", "Jade", "Louise", "Alice", "Chloé", "Lina", "Léa", "Manon", "Camille", "Sarah", "Inès", "Zoé", "Juliette", "Clara", "Charlotte", "Lucie"),
            last = listOf("Martin", "Bernard", "Thomas", "Petit", "Robert", "Richard", "Durand", "Dubois", "Moreau", "Laurent", "Simon", "Michel", "Lefebvre", "Leroy", "Roux", "David"),
            locale = "fr_FR"
        ),
        "IT" to NamePool(
            maleFirst = listOf("Leonardo", "Francesco", "Alessandro", "Lorenzo", "Mattia", "Andrea", "Gabriele", "Matteo", "Tommaso", "Riccardo", "Marco", "Luca", "Davide", "Giuseppe", "Antonio", "Federico"),
            femaleFirst = listOf("Sofia", "Giulia", "Aurora", "Alice", "Ginevra", "Emma", "Giorgia", "Greta", "Beatrice", "Anna", "Chiara", "Martina", "Sara", "Elena", "Francesca", "Valentina"),
            last = listOf("Rossi", "Russo", "Ferrari", "Esposito", "Bianchi", "Romano", "Colombo", "Ricci", "Marino", "Greco", "Bruno", "Gallo", "Conti", "De Luca", "Mancini", "Costa"),
            locale = "it_IT"
        ),
        "ES" to NamePool(
            maleFirst = listOf("Alejandro", "Daniel", "Pablo", "Álvaro", "Adrián", "David", "Diego", "Mario", "Enrique", "Marcos", "Lucas", "Sergio", "Javier", "Carlos", "Miguel", "Jorge", "Alberto", "Raúl", "Rubén", "Víctor"),
            femaleFirst = listOf("Lucía", "Sofía", "Martina", "María", "Paula", "Julia", "Daniela", "Valeria", "Alba", "Emma", "Carla", "Sara", "Carmen", "Elena", "Laura", "Marta"),
            last = listOf("García", "González", "Rodríguez", "Fernández", "López", "Martínez", "Sánchez", "Pérez", "Gómez", "Martín", "Jiménez", "Ruiz", "Hernández", "Díaz", "Moreno", "Álvarez", "Muñoz", "Romero", "Alonso", "Gutiérrez"),
            locale = "es_ES"
        ),
        "PT" to NamePool(
            maleFirst = listOf("João", "Francisco", "Santiago", "Afonso", "Duarte", "Tomás", "Martim", "Rodrigo", "Lourenço", "Diogo", "Miguel", "Tiago", "Pedro", "Rafael", "André", "Gonçalo"),
            femaleFirst = listOf("Maria", "Leonor", "Matilde", "Beatriz", "Carolina", "Mariana", "Ana", "Inês", "Margarida", "Sofia", "Lara", "Francisca", "Alice", "Joana", "Diana", "Rita"),
            last = listOf("Silva", "Santos", "Ferreira", "Pereira", "Oliveira", "Costa", "Rodrigues", "Martins", "Jesus", "Sousa", "Fernandes", "Gonçalves", "Gomes", "Lopes", "Marques", "Alves"),
            locale = "pt_PT"
        ),
        "NL" to NamePool(
            maleFirst = listOf("Noah", "Sem", "Lucas", "Liam", "Daan", "Levi", "Milan", "Bram", "Luuk", "Thijs", "Jesse", "Thomas", "Tim", "Ruben", "Jeroen", "Bas"),
            femaleFirst = listOf("Emma", "Julia", "Mila", "Tess", "Sophie", "Zoë", "Sara", "Nora", "Yara", "Eva", "Lotte", "Lisa", "Fleur", "Sanne", "Laura", "Anouk"),
            last = listOf("De Jong", "Jansen", "De Vries", "Van den Berg", "Van Dijk", "Bakker", "Janssen", "Visser", "Smit", "Meijer", "De Boer", "Mulder", "De Groot", "Bos", "Vos", "Peters"),
            locale = "nl_NL"
        ),
        "PL" to NamePool(
            maleFirst = listOf("Antoni", "Jakub", "Jan", "Szymon", "Aleksander", "Franciszek", "Filip", "Mikołaj", "Wojciech", "Kacper", "Piotr", "Michał", "Mateusz", "Krzysztof", "Tomasz", "Adam"),
            femaleFirst = listOf("Zuzanna", "Julia", "Maja", "Zofia", "Hanna", "Lena", "Alicja", "Maria", "Oliwia", "Amelia", "Wiktoria", "Natalia", "Karolina", "Aleksandra", "Anna", "Katarzyna"),
            last = listOf("Nowak", "Kowalski", "Wiśniewski", "Wójcik", "Kowalczyk", "Kamiński", "Lewandowski", "Zieliński", "Szymański", "Woźniak", "Dąbrowski", "Kozłowski", "Jankowski", "Mazur", "Kwiatkowski", "Krawczyk"),
            locale = "pl_PL"
        ),
        "RO" to NamePool(
            maleFirst = listOf("Andrei", "Alexandru", "Gabriel", "Ștefan", "Ionuț", "David", "Matei", "Mihai", "Cristian", "Daniel", "Vlad", "Adrian", "Bogdan", "Marius", "Florin", "Radu"),
            femaleFirst = listOf("Maria", "Elena", "Ioana", "Andreea", "Sofia", "Ana", "Alexandra", "Daria", "Antonia", "Gabriela", "Bianca", "Cristina", "Diana", "Laura", "Raluca", "Alina"),
            last = listOf("Popa", "Popescu", "Ionescu", "Nistor", "Stoica", "Dumitrescu", "Stan", "Gheorghe", "Rusu", "Munteanu", "Matei", "Constantinescu", "Marin", "Tudor", "Radu", "Moldovan"),
            locale = "ro_RO"
        ),

        // Americas & Oceania
        "US" to NamePool(
            maleFirst = listOf("David", "James", "John", "Robert", "Michael", "William", "Richard", "Joseph", "Thomas", "Charles", "Christopher", "Daniel", "Matthew", "Anthony", "Mark", "Steven", "Paul", "Andrew", "Joshua", "Ethan"),
            femaleFirst = listOf("Mary", "Patricia", "Jennifer", "Linda", "Elizabeth", "Barbara", "Susan", "Jessica", "Sarah", "Karen", "Lisa", "Nancy", "Emily", "Ashley", "Kimberly", "Donna", "Michelle", "Amanda", "Melissa", "Stephanie"),
            last = listOf("Smith", "Johnson", "Williams", "Brown", "Jones", "Miller", "Davis", "Garcia", "Rodriguez", "Wilson", "Martinez", "Anderson", "Taylor", "Thomas", "Hernandez", "Moore", "Martin", "Jackson", "Thompson", "White"),
            locale = "en_US"
        ),
        "BR" to NamePool(
            maleFirst = listOf("Gabriel", "Lucas", "Matheus", "Guilherme", "Pedro", "Gustavo", "Rafael", "Felipe", "Daniel", "Bruno", "Leonardo", "Rodrigo", "Marcos", "Vinicius", "Alexandre", "Thiago", "Diego", "Eduardo", "Leandro", "Caio"),
            femaleFirst = listOf("Julia", "Sophia", "Isabella", "Maria", "Mariana", "Giovanna", "Ana", "Beatriz", "Laura", "Luiza", "Larissa", "Letícia", "Amanda", "Camila", "Fernanda", "Bruna", "Gabriela", "Vitória", "Bianca", "Carolina"),
            last = listOf("Silva", "Santos", "Oliveira", "Souza", "Rodrigues", "Ferreira", "Alves", "Pereira", "Lima", "Gomes", "Costa", "Ribeiro", "Martins", "Carvalho", "Almeida", "Lopes", "Soares", "Fernandes", "Vieira", "Barbosa"),
            locale = "pt_BR"
        ),
        "MX" to NamePool(
            maleFirst = listOf("Santiago", "Mateo", "Sebastián", "Leonardo", "Matías", "Emiliano", "Diego", "Daniel", "Miguel", "Alejandro", "Carlos", "José", "Luis", "Fernando", "Jorge", "Ricardo"),
            femaleFirst = listOf("Sofía", "Valentina", "Regina", "María", "Camila", "Valeria", "Ximena", "Victoria", "Renata", "Isabella", "Natalia", "Daniela", "Fernanda", "Alejandra", "Andrea", "Paulina"),
            last = listOf("Hernández", "García", "Martínez", "López", "González", "Pérez", "Rodríguez", "Sánchez", "Ramírez", "Cruz", "Flores", "Gómez", "Morales", "Vázquez", "Jiménez", "Reyes"),
            locale = "es_LA"
        ),
        "CO" to NamePool(
            maleFirst = listOf("Santiago", "Sebastián", "Matías", "Samuel", "Alejandro", "Juan", "Andrés", "Camilo", "David", "Nicolás", "Daniel", "Felipe", "Esteban", "Mateo", "Carlos", "Julián"),
            femaleFirst = listOf("Salomé", "Mariana", "Luciana", "Valentina", "Isabella", "Sofía", "Antonella", "Gabriela", "Camila", "Valeria", "María", "Laura", "Natalia", "Juliana", "Paula", "Daniela"),
            last = listOf("Rodríguez", "Gómez", "González", "Martínez", "García", "López", "Hernández", "Sánchez", "Ramírez", "Pérez", "Díaz", "Torres", "Muñoz", "Rojas", "Moreno", "Jiménez"),
            locale = "es_LA"
        ),
        "AR" to NamePool(
            maleFirst = listOf("Mateo", "Bautista", "Juan", "Felipe", "Bruno", "Noah", "Benjamín", "Valentín", "Tomás", "Lucas", "Santiago", "Joaquín", "Lautaro", "Agustín", "Facundo", "Martín"),
            femaleFirst = listOf("Sofía", "Isabella", "Valentina", "Martina", "Emma", "Catalina", "Delfina", "Olivia", "Camila", "Lucía", "Victoria", "Agustina", "Florencia", "Micaela", "Milagros", "Julieta"),
            last = listOf("González", "Rodríguez", "Gómez", "Fernández", "López", "Díaz", "Martínez", "Pérez", "Romero", "Sánchez", "García", "Sosa", "Torres", "Álvarez", "Ruiz", "Ramírez"),
            locale = "es_LA"
        ),
        "AU" to NamePool(
            maleFirst = listOf("Oliver", "Noah", "Jack", "William", "Leo", "Lucas", "Thomas", "Henry", "Charlie", "Liam", "Ethan", "Lachlan", "Cooper", "Harrison", "James", "Alexander"),
            femaleFirst = listOf("Charlotte", "Olivia", "Amelia", "Isla", "Mia", "Ava", "Grace", "Willow", "Harper", "Chloe", "Matilda", "Zoe", "Emily", "Sophie", "Ruby", "Sienna"),
            last = listOf("Smith", "Jones", "Williams", "Brown", "Wilson", "Taylor", "Johnson", "White", "Martin", "Anderson", "Thompson", "Nguyen", "Thomas", "Walker", "Harris", "Ryan"),
            locale = "en_US"
        )
    )

    private val isoFallbackAlias: Map<String, String> = mapOf(
        // Francophone West & Central Africa -> Guinea/Senegal/Ivory Coast pools
        "BF" to "ML", "NE" to "ML", "BJ" to "TG", "TD" to "GN",
        "CG" to "CM", "CD" to "CM", "GA" to "CM", "CF" to "CM", "BI" to "CM", "RW" to "CM",
        "DJ" to "EG", "KM" to "EG", "MR" to "MA",
        // Lusophone Africa -> Brazil/Portugal
        "AO" to "BR", "MZ" to "BR", "CV" to "PT", "GW" to "PT", "ST" to "PT", "TL" to "PT",
        // Anglophone & East/South Africa
        "SL" to "NG", "LR" to "NG", "GM" to "SN",
        "UG" to "KE", "TZ" to "KE", "ZM" to "ZA", "ZW" to "ZA", "MW" to "ZA", "BW" to "ZA", "NA" to "ZA", "SZ" to "ZA", "LS" to "ZA",
        "SS" to "ET", "ER" to "ET", "SO" to "ET",
        // Middle East / Arab World
        "JO" to "EG", "SY" to "EG", "LB" to "EG", "PS" to "EG", "YE" to "SA",
        "KW" to "SA", "QA" to "SA", "BH" to "SA", "OM" to "SA", "LY" to "TN", "SD" to "EG",
        // Asia-Pacific
        "SG" to "CN", "MO" to "HK", "BN" to "MY", "LA" to "TH", "BT" to "NP", "MV" to "LK",
        "MN" to "KZ", "UZ" to "KZ", "KG" to "KZ", "TJ" to "AF", "TM" to "KZ", "AZ" to "TR",
        // Europe & CIS
        "BY" to "RU", "MD" to "RO", "GE" to "RU", "AM" to "RU",
        "AT" to "DE", "CH" to "DE", "BE" to "FR", "LU" to "FR", "MC" to "FR",
        "IE" to "GB", "NZ" to "AU", "CZ" to "PL", "SK" to "PL", "HU" to "PL",
        "BG" to "RU", "RS" to "RU", "HR" to "PL", "BA" to "PL", "SI" to "PL", "AL" to "IT",
        "SE" to "GB", "NO" to "GB", "DK" to "GB", "FI" to "GB", "GR" to "IT",
        // Americas & Caribbean
        "CA" to "US", "JM" to "US", "BS" to "US", "BB" to "US", "TT" to "US", "GY" to "US", "BZ" to "US",
        "HT" to "FR", "PE" to "CO", "CL" to "AR", "VE" to "CO", "EC" to "CO", "BO" to "CO",
        "PY" to "AR", "UY" to "AR", "CR" to "MX", "PA" to "CO", "GT" to "MX", "HN" to "MX",
        "SV" to "MX", "NI" to "MX", "DO" to "CO", "PR" to "CO", "CU" to "ES"
    )

    private fun resolvePoolForRange(rangeInput: String): NamePool? {
        val detected = CountryDialCodeHelper.detectFromPhoneNumber(rangeInput) ?: return null
        val iso = detected.isoCode.uppercase()
        return isoNamePools[iso] ?: isoFallbackAlias[iso]?.let { isoNamePools[it] } ?: isoNamePools["US"]
    }

    fun getNameForRange(rangeInput: String, targetGender: String, index: Int): Triple<String, String, String> {
        val pool = resolvePoolForRange(rangeInput) ?: isoNamePools["US"]!!
        val isFemale = targetGender.equals("female", ignoreCase = true)
        val firstList = if (isFemale) pool.femaleFirst else pool.maleFirst
        val fName = firstList[index.mod(firstList.size)]
        val lName = pool.last[(index / firstList.size).mod(pool.last.size)]
        return Triple(fName, lName, if (isFemale) "female" else "male")
    }

    fun getLocaleForRange(rangeInput: String): String {
        return resolvePoolForRange(rangeInput)?.locale ?: "en_US"
    }
}
