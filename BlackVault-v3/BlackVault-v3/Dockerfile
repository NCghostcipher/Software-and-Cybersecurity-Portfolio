FROM php:8.3-apache
RUN a2enmod rewrite headers \
 && sed -i 's/Listen 80/Listen 10000/' /etc/apache2/ports.conf \
 && sed -i 's/\*:80/\*:10000/' /etc/apache2/sites-available/000-default.conf \
 && sed -i 's#DocumentRoot /var/www/html#DocumentRoot /var/www/html/public#' /etc/apache2/sites-available/000-default.conf \
 && sed -i '/<Directory \/var\/www\/>/,/<\/Directory>/s/AllowOverride None/AllowOverride All/' /etc/apache2/apache2.conf \
 && printf '%s\n' '<IfModule mpm_prefork_module>' 'StartServers 2' 'MinSpareServers 2' 'MaxSpareServers 6' 'ServerLimit 12' 'MaxRequestWorkers 12' 'MaxConnectionsPerChild 1000' '</IfModule>' > /etc/apache2/conf-available/ctf-workers.conf \
 && a2enconf ctf-workers \
 && echo 'ServerTokens Prod' >> /etc/apache2/apache2.conf
COPY public/ /var/www/html/public/
COPY private/ /var/www/html/private/
RUN chown -R www-data:www-data /var/www/html
EXPOSE 10000
